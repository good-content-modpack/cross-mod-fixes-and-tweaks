import unittest
from pathlib import Path
from tempfile import TemporaryDirectory
from unittest.mock import patch
import verify_mixin_namespaces as contract


class NamespaceChecks(unittest.TestCase):
    def test_required_count_must_be_a_json_integer(self):
        self.assertTrue(contract.required_injector({'required': True, 'injectors': {'defaultRequire': 1}}))
        for value in (True, 1.0, '1', None):
            self.assertFalse(contract.required_injector({'required': True, 'injectors': {'defaultRequire': value}}))

    def test_falsy_non_lists_are_not_empty_mixin_lists(self):
        self.assertEqual([], contract.mixin_list({}, 'client'))
        for value in (False, 0, '', {}, None, [3], ['']):
            with self.subTest(value=value), self.assertRaises(AssertionError):
                contract.mixin_list({'client': value}, 'client')

    def test_annotation_must_attach_to_the_declared_type(self):
        prefix = 'package test; import org.spongepowered.asm.mixin.Mixin; '
        self.assertTrue(contract.direct_mixin_annotation(prefix + '@Pseudo @Mixin(targets={A.class,B.class}) class X {}', 'X'))
        for source in ('@Something(@Mixin(A.class)) class X {}', 'class X { @Mixin(A.class) int field; }'):
            self.assertFalse(contract.direct_mixin_annotation(prefix + source, 'X'))

    def test_compiled_roles_cannot_omit_an_ordinary_test_output(self):
        with TemporaryDirectory() as tmp, patch.object(contract, 'class_identity') as ident:
            roots = []
            for role in contract.ROLES:
                out = Path(tmp) / role
                out.mkdir()
                body = contract.CHUNK_IO_CLASS if role == 'chunkIoMixins' else 'ordinary.' + role
                (out / 'Prototype.class').write_text(body)
                roots.append(f'{role}={out}')
            ident.side_effect = lambda data: (data.decode(), data.decode() == contract.CHUNK_IO_CLASS)
            configured = {contract.CHUNK_IO_CLASS}
            contract.compiled_check(roots, {'com.goodcontent.crossmodfixes.mixin.'}, configured)
            with self.assertRaisesRegex(AssertionError, 'Missing explicit compiled roles: test'):
                contract.compiled_check(roots[:-1], {'com.goodcontent.crossmodfixes.mixin.'}, configured)
