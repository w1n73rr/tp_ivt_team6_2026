import json
from pathlib import Path
import subprocess
import sys
import unittest


ROOT = Path(__file__).resolve().parents[2]
SCRIPT = (ROOT / 'deploy/cd/pull.sh').read_text(encoding='utf-8')
SELECTOR = SCRIPT.split("# Select locally:", 1)[1].split("')", 1)[0]
SELECTOR = 'import json, sys\n# Select locally:' + SELECTOR


def run(number, **changes):
    result = dict(id=number * 10, run_number=number, head_sha=f'{number:040x}',
                  head_branch='master', event='push', status='completed', conclusion='success')
    return result | changes


class ReleaseSelectionTest(unittest.TestCase):
    def select(self, runs):
        return subprocess.run([sys.executable, '-c', SELECTOR],
                              input=json.dumps({'workflow_runs': runs}),
                              text=True, capture_output=True)

    def test_selects_latest_success_even_when_api_order_is_wrong(self):
        result = self.select([run(1), run(3), run(2)])
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertEqual(result.stdout.strip(), f'30 {3:040x}')

    def test_skips_failed_pending_other_branches_and_events(self):
        result = self.select([run(9, conclusion='failure'), run(8, status='in_progress', conclusion=None),
                              run(7, head_branch='dev'), run(6, event='pull_request'), run(1)])
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertEqual(result.stdout.strip(), f'10 {1:040x}')

    def test_empty_or_unsuccessful_list_fails_closed(self):
        for runs in [[], [run(1, conclusion='cancelled')]]:
            with self.subTest(runs=runs):
                result = self.select(runs)
                self.assertNotEqual(result.returncode, 0)
                self.assertEqual(result.stdout, '')

    def test_malformed_payload_fails_closed(self):
        result = self.select([{'head_branch': 'master'}])
        self.assertNotEqual(result.returncode, 0)


if __name__ == '__main__':
    unittest.main()
