import subprocess
import unittest
from pathlib import Path
from tempfile import TemporaryDirectory
from unittest.mock import patch

import generate_burnt_grass_assets as assets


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
