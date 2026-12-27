"""Unit-only metadata and source checks; no archives, Gradle, subprocesses or network."""
import hashlib
import os
from pathlib import Path
from tempfile import TemporaryDirectory
import unittest
from unittest.mock import patch

import build_upstream_interface_overrides as interface
import build_upstream_runtime_overrides_v2 as runtime
import build_upstream_startup_overrides as startup
import native_default_configs as defaults
import prepare_fuel_sdk_adpother as fuel


class MetadataTests(unittest.TestCase):
    def test_git_fixture_discards_inherited_repository_index_and_signing_config(self):
        inherited = {'PATH': '/example', 'GIT_DIR': '/external/repo', 'GIT_INDEX_FILE': '/external/index',
                     'GIT_CONFIG_COUNT': '1', 'GIT_CONFIG_KEY_0': 'commit.gpgsign', 'GIT_CONFIG_VALUE_0': 'true'}
        original = dict(inherited)
        env = defaults.git_environment(inherited)
        self.assertEqual({'PATH': '/example', 'GIT_CONFIG_NOSYSTEM': '1', 'GIT_CONFIG_GLOBAL': os.devnull}, env)
        self.assertEqual(original, inherited)

    def test_main_manifest_accepts_logical_continuation_and_rejects_named_entry_only(self):
        config = interface.PROVIDER_CONFIG.encode('utf-8')
        main = b'Manifest-Version: 1.0\r\nmIxInCoNfIgS: ' + config[:8] + b'\r\n ' + config[8:] + b'\r\n\r\n'
        interface.require_provider_registration(main)
        named_only = b'Manifest-Version: 1.0\r\n\r\nName: some-entry\r\nMixinConfigs: ' + config + b'\r\n'
        with self.assertRaises(interface.base.Rejected):
            interface.require_provider_registration(named_only)
        duplicate = b'Manifest-Version: 1.0\r\nMixinConfigs: ' + config + b'\r\nmixinconfigs: other.json\r\n'
        with self.assertRaises(interface.base.Rejected):
            interface.require_provider_registration(duplicate)

    def test_reviewed_fuel_contract_is_fixture_only_and_hash_checked(self):
        self.assertEqual(fuel.INPUT, fuel.load_fuel_spec()['artifacts'][-1]['input'])
        with self.assertRaisesRegex(runtime.Rejected, 'unreviewed runtime spec'):
            runtime.load_spec(fuel.FUEL_SPEC)
        with patch.object(fuel.v2, 'read_file', return_value=fuel.FUEL_SPEC.read_bytes() + b'\n'):
            with self.assertRaisesRegex(fuel.v2.Rejected, 'fuel SDK spec changed'):
                fuel.load_fuel_spec()

    def test_interface_receipt_uses_the_spec_snapshot_passed_to_parser(self):
        with TemporaryDirectory() as tree:
            root = Path(tree)
            spec = root / 'interface-spec.json'
            original = b'{"revision":"fixture"}'
            spec.write_bytes(original)
            inputs = root / 'inputs'
            inputs.mkdir()

            def replace_after_read(data):
                self.assertEqual(original, data)
                spec.write_bytes(b'{"revision":"different"}')
                return {'revision': 'fixture', 'artifacts': []}

            with patch.object(interface, 'parse_spec', side_effect=replace_after_read) as parser:
                receipt = interface.build(inputs, root / 'out', spec)
            parser.assert_called_once_with(original)
            self.assertEqual(hashlib.sha256(original).hexdigest(), receipt['spec_sha256'])

    def test_v2_build_and_fetch_reject_effective_spec_drift_before_io(self):
        # Whitespace-only drift is still valid schema/JSON, but not the pinned spec.
        altered = runtime.SPEC.read_bytes() + b'\n'
        with TemporaryDirectory() as tree:
            root = Path(tree)
            spec = root / 'spec.json'
            spec.write_bytes(altered)
            inputs = root / 'inputs'
            inputs.mkdir()
            output = root / 'output'
            fetch = root / 'fetch'
            with patch.object(runtime, 'SPEC', spec), patch.object(runtime, 'urlopen') as network:
                with self.assertRaisesRegex(runtime.Rejected, 'contract changed'):
                    runtime.build(inputs, output, root / 'unused.jar', spec)
                with self.assertRaisesRegex(runtime.Rejected, 'contract changed'):
                    runtime.fetch_originals(fetch, spec)
                network.assert_not_called()
            self.assertFalse(output.exists())
            self.assertFalse(fetch.exists())
        self.assertEqual('bc-runtime.3', runtime.load_spec(runtime.SUCCESSOR_SPEC)['revision'])

    def test_verified_helper_bytes_are_loaded_once_and_drift_is_rejected(self):
        source = b'value = 17\n'
        expected = hashlib.sha256(source).hexdigest()
        with TemporaryDirectory() as tree:
            helper = Path(tree) / 'helper.py'
            helper.write_bytes(source)
            with patch.object(Path, 'read_bytes', side_effect=[source, AssertionError('read again')]) as read:
                module = startup.load_verified_helper(helper, expected)
                self.assertEqual(17, module.value)
                self.assertEqual(str(helper), module.__file__)
                read.assert_called_once()
            helper.write_bytes(b'value = 42\n')
            with self.assertRaisesRegex(ValueError, 'helper drift'):
                startup.load_verified_helper(helper, expected)


if __name__ == '__main__':
    unittest.main()
