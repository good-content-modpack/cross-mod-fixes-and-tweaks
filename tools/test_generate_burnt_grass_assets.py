import json
import subprocess
import zipfile
import unittest
from pathlib import Path
from tempfile import TemporaryDirectory
from unittest.mock import patch

import generate_burnt_grass_assets as assets


class ResolutionTests(unittest.TestCase):
    def setUp(self):
        self.root = Path(self.enterContext(TemporaryDirectory()))

    def jar(self, name, entries):
        with zipfile.ZipFile(self.root / name, 'w') as jar:
            for path, data in entries.items():
                jar.writestr(path, json.dumps(data) if isinstance(data, dict) else data)

    def test_exact_asset_paths_and_child_aliases_are_resolved_after_the_overlay(self):
        self.jar('addon-first.jar', {'assets/plant/lang/en_us.json': {'a': 'translated'}})
        self.jar('real-models.jar', {
            'assets/plant/models/inherit.json': {'textures': {'north': '#side', 'bottom': 'block/dirt'}},
            'assets/plant/models/override.json': {'textures': {'north': '#side', 'side': 'block/old'}},
            'assets/other/models/leaf.json': {'parent': 'plant:inherit', 'textures': {'side': 'block/new'}},
            'assets/other/models/root.json': {'parent': 'plant:override', 'textures': {'side': 'block/newer'}}})
        with patch.object(assets, 'JARS', assets.discover_mod_jars(self.root)):
            self.assertEqual({'north': 'other:block/new', 'side': 'other:block/new', 'bottom': 'plant:block/dirt'},
                             assets.resolve_model_textures('other:leaf', 'other'))
            self.assertEqual('other:block/newer', assets.resolve_model_textures('other:root', 'other')['north'])

    def test_invalid_models_are_not_mistaken_for_missing_optional_assets(self):
        self.jar('models.jar', {'assets/plant/blockstates/grass.json': {'variants': {'': {'model': 'plant:grass'}}},
                                'assets/plant/models/grass.json': '{ invalid JSON'})
        with patch.object(assets, 'JARS', assets.discover_mod_jars(self.root)):
            with self.assertRaises(json.JSONDecodeError):
                assets.resolve_source_textures('plant:grass')
            self.assertEqual((None, None), assets.resolve_source_textures('missing:grass'))
        for bad in ({'side': ('#side', 'plant')}, {'side': ('#north', 'plant'), 'north': ('#side', 'plant')}):
            with self.assertRaisesRegex(ValueError, 'Cyclic texture alias: side'):
                assets.resolve_texture_reference('side', bad)
        with self.assertRaisesRegex(ValueError, 'Unresolved model texture alias #unset'):
            assets.resolve_texture_reference('side', {'side': ('#unset', 'plant')})

    def test_optional_absent_texture_namespace_uses_required_fallback(self):
        self.jar('fallback.jar', {'assets/burnt/textures/block/fallback.png': b'synthetic texture'})
        out = self.root / 'converted.png'
        with patch.object(assets, 'JARS', assets.discover_mod_jars(self.root)):
            assets.extract_texture('optional:block/name', 'burnt:block/fallback', out, False)
            self.assertEqual(b'synthetic texture', out.read_bytes())
            with self.assertRaisesRegex(assets.MissingAsset, 'burnt/textures/block/missing.png'):
                assets.extract_texture('optional:block/name', 'burnt:block/missing', out, False)

    def test_external_manifest_validates_before_any_generation(self):
        manifest = self.root / 'map.json'
        with self.assertRaisesRegex(ValueError, '--manifest'):
            assets.load_entries(manifest)
        for data in ({'values': []}, {'values': [{'source': 'bad:../file'}]}, {'values': [{'source': 'test:ok', 'target': 2}]}):
            manifest.write_text(json.dumps(data))
            with self.assertRaises(ValueError):
                assets.load_entries(manifest)
        values = [{'source': 'test:grass', 'target': 'cross_mod_fixes:burnt_grass'}]
        manifest.write_text(json.dumps({'values': values}))
        self.assertEqual(values, assets.load_entries(manifest))


class PublicationTests(unittest.TestCase):
    entries = [{'source': 'provider:meadow_grass'}]

    def setUp(self):
        workspace = Path(self.enterContext(TemporaryDirectory())).resolve()
        self.staging = workspace / 'staging'
        self.staging.mkdir()
        self.assets = workspace / 'assets'
        self.data = workspace / 'data'
        self.shared_model = self.assets / 'models/item/flint_shard.json'
        self.previous = self.assets / 'models/item/burnt_meadow_grass.json'
        self.shared_model.parent.mkdir(parents=True)
        self.shared_model.write_text('unrelated')
        self.previous.write_text('previous')
        self.javac = self.enterContext(patch.object(assets.subprocess, 'run'))
        self.enterContext(patch.object(assets, 'resolve_source_textures', return_value=(None, None)))

    @staticmethod
    def texture(ref, fallback, path, **options):
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_bytes(b'mocked conversion output')

    def test_conversion_failure_preserves_previous_and_unrelated_resources(self):
        def fail_after_writing(ref, fallback, path, **options):
            self.texture(ref, fallback, path, **options)
            if path.name.endswith('_bottom.png'):
                raise subprocess.CalledProcessError(1, 'mocked converter')

        with patch.object(assets, 'extract_texture', side_effect=fail_after_writing):
            with self.assertRaises(subprocess.CalledProcessError):
                assets.generate(self.staging, self.entries, self.assets, self.data)
        self.assertEqual('unrelated', self.shared_model.read_text())
        self.assertEqual('previous', self.previous.read_text())
        self.assertFalse(self.data.exists())

    def test_success_only_publishes_current_owned_files(self):
        with patch.object(assets, 'extract_texture', side_effect=self.texture):
            assets.generate(self.staging, self.entries, self.assets, self.data)
        self.assertEqual('unrelated', self.shared_model.read_text())
        self.assertIn('cross_mod_fixes:block/burnt_meadow_grass', self.previous.read_text())
        self.assertTrue((self.data / 'loot_tables/blocks/burnt_meadow_grass.json').is_file())
        self.assertIn(str(self.staging / 'classes'), self.javac.call_args.args[0])

    def test_ambiguous_and_unscoped_targets_fail_before_conversion(self):
        for entries in ([{'source': 'a:../escape'}], self.entries + [{'source': 'other:meadow_grass'}]):
            with self.subTest(entries=entries), self.assertRaises(ValueError):
                assets.generate(self.staging, entries, self.assets, self.data)
        self.javac.assert_not_called()
        self.assertEqual('previous', self.previous.read_text())
