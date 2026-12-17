import io
import json
import os
import tempfile
import unittest
from contextlib import redirect_stderr, redirect_stdout
from pathlib import Path
from unittest import mock

import coverage_rules as coverage

JACOCO = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<report name="Puffin server">
  <package name="io/github/yattapaul/puffin/server/web">
    <counter type="LINE" missed="1" covered="1"/>
  </package>
  <counter type="INSTRUCTION" missed="5" covered="15"/>
  <counter type="LINE" missed="1" covered="3"/>
</report>
"""

COBERTURA = """<?xml version="1.0" ?>
<coverage lines-valid="{valid}" lines-covered="{covered}" line-rate="0.5" branches-valid="0" branches-covered="0">
  <sources><source>/somewhere</source></sources>
  <packages/>
</coverage>
"""


def entry(covered, total):
    return {"covered": covered, "total": total, "percent": coverage.percent(covered, total)}


class SummaryTest(unittest.TestCase):
    def test_reads_the_line_totals_of_all_components(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            self._write(root, "server", JACOCO)
            self._write(root, "admin-spa", COBERTURA.format(valid=2, covered=1))
            self._write(root, "webclient", COBERTURA.format(valid=0, covered=0))

            summary = coverage.summarize(root)

        self.assertEqual(summary["server"], {"covered": 3, "total": 4, "percent": 75.0})
        self.assertEqual(summary["admin-spa"], {"covered": 1, "total": 2, "percent": 50.0})
        self.assertEqual(summary["webclient"], {"covered": 0, "total": 0, "percent": None})

    def test_fails_when_a_report_is_missing(self):
        with tempfile.TemporaryDirectory() as directory:
            with self.assertRaises(SystemExit) as raised:
                coverage.summarize(Path(directory))
        self.assertIn("Coverage report of server not found", str(raised.exception))

    @staticmethod
    def _write(root, component, content):
        path = root / coverage.REPORTS[component][1]
        path.parent.mkdir(parents=True)
        path.write_text(content, encoding="utf-8")


class CompareTest(unittest.TestCase):
    def test_passes_when_coverage_stays_or_rises(self):
        passed, table = coverage.compare({"server": entry(80, 100)}, {"server": entry(81, 100)}, 0.5)
        self.assertTrue(passed)
        self.assertIn("| server | 80.00 % | 81.00 % | +1.00 pp | passed |", table)

    def test_passes_within_the_tolerance(self):
        passed, _ = coverage.compare({"server": entry(800, 1000)}, {"server": entry(795, 1000)}, 0.5)
        self.assertTrue(passed)

    def test_fails_when_coverage_drops_by_more_than_the_tolerance(self):
        baseline = {"server": entry(80, 100), "admin-spa": entry(50, 100)}
        current = {"server": entry(80, 100), "admin-spa": entry(494, 1000)}

        passed, table = coverage.compare(baseline, current, 0.5)

        self.assertFalse(passed)
        self.assertIn("| admin-spa | 50.00 % | 49.40 % | -0.60 pp | **failed**", table)
        self.assertIn("| server | 80.00 % | 80.00 % | +0.00 pp | passed |", table)

    def test_does_not_compare_a_component_without_baseline_or_without_lines(self):
        baseline = {"server": entry(0, 0)}
        current = {"server": entry(1, 2), "webclient": entry(1, 2)}

        passed, table = coverage.compare(baseline, current, 0.5)

        self.assertTrue(passed)
        self.assertIn("| server | – | 50.00 % | – | no comparison |", table)
        self.assertIn("| webclient | – | 50.00 % | – | no comparison |", table)


class CompareCommandTest(unittest.TestCase):
    def setUp(self):
        # In GitHub Actions, the commands would write to the job summary and annotate the job.
        environment = {k: v for k, v in os.environ.items() if k not in ("GITHUB_ACTIONS", "GITHUB_STEP_SUMMARY")}
        self.enterContext(mock.patch.dict(os.environ, environment, clear=True))
        self.enterContext(redirect_stdout(io.StringIO()))
        self.enterContext(redirect_stderr(io.StringIO()))

    def test_exit_code_fails_on_a_drop(self):
        with tempfile.TemporaryDirectory() as directory:
            baseline = self._write(directory, "baseline.json", {"server": entry(9, 10)})
            current = self._write(directory, "current.json", {"server": entry(8, 10)})

            self.assertEqual(coverage.main(["compare", "--baseline", baseline, "--current", current]), 1)
            self.assertEqual(coverage.main(["compare", "--baseline", current, "--current", baseline]), 0)

    def test_passes_with_a_warning_without_baseline(self):
        with tempfile.TemporaryDirectory() as directory:
            current = self._write(directory, "current.json", {"server": entry(8, 10)})
            missing = str(Path(directory) / "missing.json")

            self.assertEqual(coverage.main(["compare", "--baseline", missing, "--current", current]), 0)

    @staticmethod
    def _write(directory, name, content):
        path = Path(directory) / name
        path.write_text(json.dumps(content), encoding="utf-8")
        return str(path)


if __name__ == "__main__":
    unittest.main()
