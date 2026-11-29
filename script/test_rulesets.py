import importlib.util
import json
from pathlib import Path
import unittest

spec = importlib.util.spec_from_file_location('rulesets', Path(__file__).with_name('rulesets.py'))
rulesets = importlib.util.module_from_spec(spec)
spec.loader.exec_module(rulesets)

LIVE = {
    'id': 7, 'node_id': 'RRS_1', '_links': {'self': {}}, 'source_type': 'Repository', 'source': 'o/r',
    'created_at': '2026-11-14T22:36:59Z', 'updated_at': '2026-11-14T22:36:59Z', 'current_user_can_bypass': 'never',
    'name': 'release-tags', 'target': 'tag', 'enforcement': 'active',
    'bypass_actors': [{'actor_id': 5, 'actor_type': 'RepositoryRole', 'bypass_mode': 'always'}],
    'conditions': {'ref_name': {'include': ['refs/tags/v*'], 'exclude': []}},
    'rules': [{'type': 'deletion'}, {'type': 'required_signatures'}],
}


class CanonicalTests(unittest.TestCase):
    def test_keeps_only_managed_fields(self):
        self.assertEqual(set(rulesets.canonical(LIVE)), set(rulesets.MANAGED_KEYS))

    def test_ignores_order_and_server_metadata(self):
        file_version = {
            **LIVE, 'id': 999, 'updated_at': 'later', 'current_user_can_bypass': 'always',
            'rules': [{'type': 'required_signatures'}, {'type': 'deletion'}],
            'bypass_actors': [{'actor_type': 'RepositoryRole', 'actor_id': 5}],
        }
        self.assertEqual(rulesets.differing_keys(file_version, LIVE), [])
        self.assertEqual(rulesets.plan_action(file_version, LIVE), 'ok')

    def test_reports_only_the_changed_keys(self):
        changed = {**LIVE, 'bypass_actors': [], 'enforcement': 'disabled'}
        self.assertEqual(rulesets.differing_keys(changed, LIVE), ['enforcement', 'bypass_actors'])
        self.assertEqual(rulesets.plan_action(changed, LIVE), 'update: enforcement, bypass_actors')

    def test_missing_on_github_means_create(self):
        self.assertEqual(rulesets.plan_action(LIVE, None), 'create')


class RepositoryDefinitionsTests(unittest.TestCase):
    def setUp(self):
        self.definitions = rulesets.load_definitions(rulesets.RULESETS_DIR)

    def test_well_formed_and_stored_canonically(self):
        for name, (path, ruleset) in self.definitions.items():
            with self.subTest(name):
                self.assertEqual(path.name, rulesets.slug(name) + '.json')
                self.assertEqual(ruleset['enforcement'], 'active')
                self.assertEqual(json.loads(path.read_text()), rulesets.canonical(ruleset))

    def test_main_integrity_binds_everyone(self):
        integrity = self.definitions['main-integrity'][1]
        self.assertEqual(integrity['conditions']['ref_name']['include'], ['~DEFAULT_BRANCH'])
        self.assertEqual(integrity['bypass_actors'], [])
        self.assertEqual(sorted(rule['type'] for rule in integrity['rules']),
                         ['deletion', 'non_fast_forward', 'required_linear_history', 'required_signatures'])

    def test_only_repository_admins_bypass_the_pull_request_rule(self):
        pull_requests = self.definitions['require-pr-on-default'][1]
        self.assertEqual(pull_requests['conditions']['ref_name']['include'], ['~DEFAULT_BRANCH'])
        self.assertEqual(pull_requests['bypass_actors'],
                         [{'actor_id': 5, 'actor_type': 'RepositoryRole', 'bypass_mode': 'always'}])
        self.assertIn('pull_request', [rule['type'] for rule in pull_requests['rules']])

    def test_signatures_are_required_everywhere(self):
        self.assertEqual(self.definitions['signed-commits-all'][1]['conditions']['ref_name']['include'], ['~ALL'])
        for name in ('signed-commits-all', 'release-tags'):
            self.assertEqual(self.definitions[name][1]['bypass_actors'], [], name)
            self.assertIn('required_signatures', [rule['type'] for rule in self.definitions[name][1]['rules']], name)


if __name__ == '__main__':
    unittest.main()
