import json
from pathlib import Path
import runpy
from tempfile import TemporaryDirectory
import unittest
from unittest.mock import patch

import catalogue_inputs as inventory


class PreflightTests(unittest.TestCase):
    def test_exactly_44_distinct_valid_ids_are_required_even_with_python_optimization(self):
        with TemporaryDirectory() as tree:
            combat = Path(tree) / 'combat.json'
            rows = [{'item': f'test:item_{number}'} for number in range(44)]
            combat.write_text(json.dumps({'tools': rows[:20], 'weapons': rows[20:]}))
            self.assertEqual(rows, inventory.combat_items(combat))
            rows[-1] = rows[0]
            combat.write_text(json.dumps({'tools': rows[:20], 'weapons': rows[20:]}))
            with self.assertRaisesRegex(ValueError, '44 distinct'):
                inventory.combat_items(combat)
    def test_cold_cache_stops_real_generator_before_archive_reads_or_output_writes(self):
        require = inventory.require_catalogue_inputs
        with TemporaryDirectory() as tree:
            root = Path(tree)
            cache = root / 'cold-cache'
            fake_inputs = lambda *args: require(cache, root / 'audit', root / 'pack')
            generator = Path(inventory.__file__).with_name('build_catalogue.py')
            with patch.object(inventory, 'require_catalogue_inputs', side_effect=fake_inputs), \
                    patch('zipfile.ZipFile') as archive, patch.object(Path, 'write_text') as publish:
                with self.assertRaisesRegex(ValueError, 'reviewed cache ' + str(cache)):
                    runpy.run_path(str(generator))
            archive.assert_not_called()
            publish.assert_not_called()

    def test_only_complete_reviewed_input_inventory_is_returned(self):
        with TemporaryDirectory() as tree:
            root = Path(tree)
            cache, audit, pack = (root / name for name in ('cache', 'audit', 'pack'))
            jars = tuple(cache / name for name in inventory.ARCHIVES)
            regs = tuple(audit / name for name, _ in inventory.REGISTRATIONS)
            for path in (*jars, *regs, pack / inventory.COMBAT, cache / 'extra.jar'):
                path.parent.mkdir(parents=True, exist_ok=True)
                path.write_text('fixture bytes are never opened')
            self.assertEqual(jars, inventory.require_catalogue_inputs(cache, audit, pack)[0])
            jars[-1].write_bytes(b'')
            with self.assertRaisesRegex(ValueError, jars[-1].name):
                inventory.require_catalogue_inputs(cache, audit, pack)
