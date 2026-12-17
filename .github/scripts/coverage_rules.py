#!/usr/bin/env python3
"""Coverage rules of the CI (AW-6), also usable on a developer machine.

Commands:
  summary   Reads the coverage reports of all components and writes their line coverage as JSON.
  compare   Fails if the total line coverage of a component dropped against a baseline summary.
  new-code  Runs diff-cover: fails if less than 80 % of the new and changed lines are covered.

Run the builds first, see docs/developer-guide/ci-checks.md.
"""

import argparse
import json
import os
import shutil
import subprocess
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

REPO_ROOT = Path(__file__).resolve().parents[2]

# Component name -> (report format, report path relative to the repository root).
REPORTS = {
    "server": ("jacoco", "server/target/site/jacoco/jacoco.xml"),
    "admin-spa": ("cobertura", "admin-spa/coverage/admin-spa/cobertura-coverage.xml"),
    "webclient": ("cobertura", "webclient/coverage/webclient/cobertura-coverage.xml"),
}
JAVA_SOURCE_ROOT = "server/src/main/java"

NEW_CODE_MINIMUM = 80.0
TOTAL_TOLERANCE = 0.5


def read_line_counts(report_format, path):
    """Returns (covered, total) lines of a JaCoCo or Cobertura XML report."""
    root = ET.parse(path).getroot()
    if report_format == "jacoco":
        for counter in root.findall("counter"):
            if counter.get("type") == "LINE":
                covered = int(counter.get("covered"))
                return covered, covered + int(counter.get("missed"))
        return 0, 0
    if report_format == "cobertura":
        return int(root.get("lines-covered")), int(root.get("lines-valid"))
    raise ValueError(f"Unknown report format: {report_format}")


def percent(covered, total):
    return None if total == 0 else round(100.0 * covered / total, 2)


def summarize(root):
    summary = {}
    for component, (report_format, relative_path) in REPORTS.items():
        path = root / relative_path
        if not path.is_file():
            raise SystemExit(f"Coverage report of {component} not found: {path}. Run its build and tests first.")
        covered, total = read_line_counts(report_format, path)
        summary[component] = {"covered": covered, "total": total, "percent": percent(covered, total)}
    return summary


def format_percent(value):
    return "–" if value is None else f"{value:.2f} %"


def compare(baseline, current, tolerance):
    """Returns (passed, markdown table)."""
    rows = ["| Component | Baseline (main) | This change | Difference | Result |", "| --- | --- | --- | --- | --- |"]
    passed = True
    for component, now in current.items():
        before = baseline.get(component)
        before_percent = before["percent"] if before else None
        if before_percent is None or now["percent"] is None:
            difference, result = "–", "no comparison"
        else:
            delta = round(now["percent"] - before_percent, 2)
            difference = f"{delta:+.2f} pp"
            if delta < -tolerance:
                result = f"**failed**: dropped by more than {tolerance} pp"
                passed = False
            else:
                result = "passed"
        rows.append(
            f"| {component} | {format_percent(before_percent)} | {format_percent(now['percent'])} | {difference} | {result} |"
        )
    return passed, "\n".join(rows)


def write_step_summary(text):
    summary_file = os.environ.get("GITHUB_STEP_SUMMARY")
    if summary_file:
        with open(summary_file, "a", encoding="utf-8") as handle:
            handle.write(text + "\n\n")


def command_summary(args):
    summary = summarize(Path(args.root))
    output = Path(args.output)
    output.parent.mkdir(parents=True, exist_ok=True)
    output.write_text(json.dumps(summary, indent=2) + "\n", encoding="utf-8")
    rows = ["| Component | Covered lines | Lines | Line coverage |", "| --- | --- | --- | --- |"]
    rows += [
        f"| {name} | {values['covered']} | {values['total']} | {format_percent(values['percent'])} |"
        for name, values in summary.items()
    ]
    table = "\n".join(rows)
    print(table)
    write_step_summary("### Total line coverage\n\n" + table)
    return 0


def command_compare(args):
    current = json.loads(Path(args.current).read_text(encoding="utf-8"))
    baseline_path = Path(args.baseline)
    if not baseline_path.is_file():
        message = (
            f"No baseline found ({baseline_path}), so the total coverage is not compared."
            " See docs/developer-guide/ci-checks.md for how to create one."
        )
        print(f"::warning::{message}" if os.environ.get("GITHUB_ACTIONS") else message)
        write_step_summary("### Total line coverage against main\n\n" + message)
        return 0
    baseline = json.loads(baseline_path.read_text(encoding="utf-8"))
    passed, table = compare(baseline, current, args.tolerance)
    print(table)
    verdict = (
        "passed"
        if passed
        else f"failed: the total line coverage of a component must not drop by more than {args.tolerance} percentage points"
    )
    write_step_summary(f"### Total line coverage against main: {verdict}\n\n" + table)
    if not passed:
        print(f"Total coverage check {verdict}.", file=sys.stderr)
    return 0 if passed else 1


def command_new_code(args):
    # Next to the interpreter first, so a virtual environment works without being activated.
    beside_python = Path(sys.executable).parent / "diff-cover"
    diff_cover = str(beside_python) if beside_python.is_file() else shutil.which("diff-cover")
    if diff_cover is None:
        raise SystemExit("diff-cover is not installed: pip install --require-hashes -r .github/scripts/requirements.txt")
    root = Path(args.root)
    reports = [str(root / path) for _, path in REPORTS.values()]
    missing = [report for report in reports if not Path(report).is_file()]
    if missing:
        raise SystemExit(f"Coverage reports not found: {', '.join(missing)}. Run the builds and tests first.")
    command = [
        diff_cover,
        *reports,
        f"--compare-branch={args.compare_branch}",
        "--src-roots",
        str(root / JAVA_SOURCE_ROOT),
        f"--fail-under={NEW_CODE_MINIMUM:g}",
    ]
    if args.markdown:
        command.append(f"--format=markdown:{args.markdown}")
    status = subprocess.call(command, cwd=root)
    if args.markdown and Path(args.markdown).is_file():
        verdict = "passed" if status == 0 else f"failed: less than {NEW_CODE_MINIMUM:g} % of the changed lines are covered"
        write_step_summary(f"### New and changed code: {verdict}\n\n" + Path(args.markdown).read_text(encoding="utf-8"))
    return status


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    commands = parser.add_subparsers(dest="command", required=True)

    summary = commands.add_parser("summary", help="write the line coverage of all components as JSON")
    summary.add_argument("--root", default=str(REPO_ROOT), help="repository root (default: this repository)")
    summary.add_argument("--output", default="coverage-summary.json", help="JSON file to write")
    summary.set_defaults(handler=command_summary)

    comparison = commands.add_parser("compare", help="fail if the total coverage of a component dropped")
    comparison.add_argument("--baseline", required=True, help="summary of the last green run on main")
    comparison.add_argument("--current", default="coverage-summary.json", help="summary of this change")
    comparison.add_argument(
        "--tolerance", type=float, default=TOTAL_TOLERANCE, help="allowed drop in percentage points (default: 0.5)"
    )
    comparison.set_defaults(handler=command_compare)

    new_code = commands.add_parser("new-code", help="fail if less than 80 %% of the changed lines are covered")
    new_code.add_argument("--root", default=str(REPO_ROOT), help="repository root (default: this repository)")
    new_code.add_argument("--compare-branch", default="origin/main", help="branch to diff against (default: origin/main)")
    new_code.add_argument("--markdown", help="also write the report as Markdown to this file")
    new_code.set_defaults(handler=command_new_code)

    args = parser.parse_args(argv)
    return args.handler(args)


if __name__ == "__main__":
    sys.exit(main())
