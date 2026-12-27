"""Unit tests for effective wrapper properties; no downloads or Gradle invocation."""

import importlib.util
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parent
SPEC = importlib.util.spec_from_file_location('bootstrap_wrapper', ROOT / 'bootstrap-wrapper.py')
BOOTSTRAP = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(BOOTSTRAP)


class WrapperPropertiesTest(unittest.TestCase):
    def setUp(self):
        self.props = (ROOT / 'wrapper/gradle-wrapper.properties').read_text(encoding='ascii')

    def test_exact_pinned_wrapper_properties(self):
        self.assertEqual('8.8', BOOTSTRAP.pinned_distribution(self.props))
        self.assertEqual('8.8', BOOTSTRAP.pinned_distribution(self.props.replace('\n', '\r\n')))

    def test_duplicate_critical_keys_are_rejected_even_if_the_first_values_match(self):
        for key in ('distributionUrl', 'distributionSha256Sum'):
            repeated = next(line for line in self.props.splitlines() if line.startswith(key + '='))
            with self.subTest(key=key), self.assertRaises(RuntimeError):
                BOOTSTRAP.pinned_distribution(self.props + '\n' + repeated)

    def test_noncanonical_properties_fail_before_provisioning(self):
        for extra in (' distributionUrl : invalid', 'distribution\\u0055rl=invalid', 'networkTimeout=123\\'):
            with self.subTest(property=extra), self.assertRaises(RuntimeError):
                BOOTSTRAP.pinned_distribution(self.props + '\n' + extra)
        with self.assertRaises(RuntimeError):
            BOOTSTRAP.pinned_distribution(self.props.replace(BOOTSTRAP.DISTRIBUTIONS['8.8'], '0' * 64))


if __name__ == '__main__':
    unittest.main()
