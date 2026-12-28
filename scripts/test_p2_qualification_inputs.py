from io import BytesIO
from pathlib import Path
from tempfile import TemporaryDirectory
import struct
import unittest
from unittest.mock import patch
import zipfile
import zlib

import build_upstream_interface_overrides as interface
import build_upstream_runtime_overrides_v2 as runtime
import build_upstream_startup_overrides as startup
import native_default_configs as defaults
import qualification_bundle
import test_upstream_startup_overrides as controls


def archive(entries, compression=zipfile.ZIP_STORED):
    output = BytesIO()
    with zipfile.ZipFile(output, 'w', compression) as jar:
        for name, data in entries:
            jar.writestr(name, data)
    return output.getvalue()


class QualificationInputUnits(unittest.TestCase):
    def test_provider_config_and_relocation_reject_rebound_numeric_types(self):
        with TemporaryDirectory() as tmp:
            provider = Path(tmp) / interface.PROVIDER
            config = dict(interface.PROVIDER_CONFIG_VALUE, required=1)
            changed = interface.base.encode_json(config)
            provider.write_bytes(archive([(interface.PROVIDER_CONFIG, changed)]))
            with self.assertRaisesRegex(ValueError, 'exact required'):
                interface.validate_provider(provider, {'provider_entries': {interface.PROVIDER_CONFIG: interface.sha(changed)}})
        original = interface.base.encode_json({'mixins': ['Only'], 'injectors': {'defaultRequire': 1}})
        before = {'mixins': ['Only'], 'injectors': {'defaultRequire': True}}
        with self.assertRaisesRegex(ValueError, 'exact old config'):
            interface.relocate(original, {'sha256': interface.sha(original), 'before': before, 'move_to_client': ['Only']})

    def test_fsync_failure_does_not_publish_and_retry_is_possible(self):
        with TemporaryDirectory() as tmp:
            final = Path(tmp) / 'output'
            files = [('unit.jar', b'fixture bytes'), ('receipt.json', b'{}')]
            with patch.object(qualification_bundle.os, 'fsync', side_effect=[None, OSError('failed flush')]):
                with self.assertRaisesRegex(OSError, 'failed flush'):
                    qualification_bundle.publish_fresh_files(final, files)
            self.assertFalse(final.exists())
            qualification_bundle.publish_fresh_files(final, files)
            self.assertEqual(dict(files), {p.name: p.read_bytes() for p in final.iterdir()})

    def test_archive_with_prefix_checksum_cannot_hide_an_understated_payload(self):
        for method in (zipfile.ZIP_STORED, zipfile.ZIP_DEFLATED):
            with self.subTest(method=method):
                original = archive([('config.json', b'ok followed by more')], method)
                bad = bytearray(original)
                central = original.index(b'PK\x01\x02')
                for crc, size in ((14, 22), (central + 16, central + 24)):
                    struct.pack_into('<I', bad, crc, zlib.crc32(b'ok'))
                    struct.pack_into('<I', bad, size, 2)
                self.assertEqual(b'ok followed by more', runtime.archive(original)[1]['config.json'])
                with self.assertRaises(runtime.Rejected):
                    runtime.archive(bytes(bad))

    def test_recursive_inventory_rejects_ambiguous_class_path(self):
        raw = archive([('nested.jar!Target.class', b'outside'), ('nested.jar', archive([('Target.class', b'inside')]))])
        with self.assertRaisesRegex(runtime.Rejected, 'delimiter'):
            runtime.inventory(raw)

    def test_non_object_provider_config_rejected_before_field_reads(self):
        name = 'bc.mixins.json'
        with patch.object(runtime, 'require_forge_registration'):
            with self.assertRaisesRegex(runtime.Rejected, 'JSON object'):
                runtime.check_compat(archive([(name, b'[]')]), {'config': name})

    def test_archive_reader_is_nonblocking_before_descriptor_type_check(self):
        with TemporaryDirectory() as tmp:
            source = Path(tmp) / 'original.jar'; source.write_bytes(b'unit')
            native_open = runtime.os.open
            with patch.object(runtime.os, 'open', wraps=native_open) as opened:
                self.assertEqual(b'unit', runtime.read_file(source))
                self.assertTrue(opened.call_args.args[1] & runtime.os.O_NONBLOCK)

    def test_startup_originals_and_tool_cache_do_not_fetch_offline(self):
        with TemporaryDirectory() as tmp:
            root = Path(tmp)
            item = {'input': 'a.jar', 'sha256': startup.sha(b'unit'), 'sha1': startup.sha(b'unit', 'sha1')}
            spec = {'artifact': item, 'citadel': dict(item, input='b.jar')}
            with patch.object(startup, 'load_spec', return_value=spec):
                with self.assertRaisesRegex(ValueError, 'offline startup qualification'):
                    startup.fetch_originals(root / 'missing', offline=True)
            tool = ('testing.invalid.group', 'tool', '1', item['sha256'], 'https://example.invalid/')
            cache = root / 'tools'
            with patch.object(controls, 'TOOLS', [tool]), patch.object(controls.urllib.request, 'urlopen') as fetch:
                with self.assertRaisesRegex(ValueError, 'offline startup controls'):
                    controls.tools(root, cache=cache, offline=True)
                fetch.assert_not_called()
                fetch.return_value.__enter__.return_value = BytesIO(b'unit')
                output = controls.tools(root, cache=cache)
                self.assertEqual(b'unit', output[0].read_bytes())
                self.assertEqual(output, controls.tools(root / 'different-attempt', cache=cache, offline=True))
                fetch.assert_called_once()

    def test_snapshot_origin_must_be_a_commit_not_a_tree(self):
        with TemporaryDirectory() as tmp:
            snapshot = Path(tmp)
            for name in defaults.APPROVED:
                path = snapshot / name
                path.parent.mkdir(exist_ok=True)
                path.write_bytes(b'unit')
            origin = {'files': dict.fromkeys(defaults.APPROVED), 'root_head': '1' * 40}
            (snapshot / 'origin.json').write_text(runtime.encode_json(origin).decode())
            with patch.object(defaults, 'authority', return_value=origin), patch.object(defaults, 'git', return_value=b'tree\n') as git:
                with self.assertRaisesRegex(defaults.FixtureError, 'Git commit'):
                    defaults.validate_snapshot(snapshot, snapshot)
                git.assert_called_once_with(snapshot, 'cat-file', '-t', origin['root_head'])

    def test_member_invisible_annotation_sharing_is_accounted_before_rewrite(self):
        u2 = lambda n: struct.pack('>H', n)
        strings = [b'RuntimeVisibleAnnotations', b'RuntimeInvisibleAnnotations', b'LIssue;', b'key', b'old', b'member', b'I']
        cp = b''.join(b'\x01' + u2(len(s)) + s for s in strings)
        row = u2(1) + u2(3) + u2(1) + u2(4) + b's' + u2(5)
        attr = lambda i: u2(i) + struct.pack('>I', len(row)) + row
        member = u2(0) + u2(6) + u2(7) + u2(1) + attr(2)
        # ClassFile's annotation parser never loads the synthetic class or resolves this_class.
        raw = b'\xca\xfe\xba\xbe\x00\x00\x00\x3d' + u2(len(strings) + 1) + cp + u2(0) * 4
        tail = u2(0) + u2(1) + attr(1)
        good = raw + u2(0) + tail
        shared = raw + u2(1) + member + tail
        spec = dict(annotation='LIssue;', mod_id='old', element='key', before='old', after='new', path='Test.class')
        # Use 'modId' for the one visible entry so patch_class reaches the actual sharing guard.
        strings[3] = b'modId'
        for body, expected in ((good, False), (shared, True)):
            body = body.replace(u2(3) + b'key', u2(5) + b'modId', 1)
            contract = dict(spec, element='modId', before_sha256=startup.sha(body))
            if expected:
                with self.assertRaisesRegex(ValueError, 'shared'):
                    startup.patch_class(body, contract)
            else:
                self.assertIn(b'new', startup.patch_class(body, contract)[0])
