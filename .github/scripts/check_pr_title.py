#!/usr/bin/env python3
"""Checks that a pull request title has the format type(scope): text (PUFFIN-n) (E-61).

With a squash merge, the title becomes the commit title on main, so it follows the commit rules (AW-4).
Types and scopes are the lists on the planning page "Versionierung und Releases", repeated in
docs/developer-guide/conventions.md; keep all three in step.

Usage: check_pr_title.py "feat(server): send SMTP test mail with failure cause (PUFFIN-42)"
"""

import os
import re
import sys

TYPES = ("feat", "fix", "refactor", "test", "docs", "build", "ci", "chore")
SCOPES = ("server", "admin", "webclient", "api", "build", "repo")

TITLE = re.compile(
    r"(?P<type>[a-z]+)\((?P<scope>[a-z]+)\)!?: (?P<text>\S(?:.*\S)?) \(PUFFIN-[1-9][0-9]*\)"
)


def problems(title):
    """Returns what is wrong with the title; an empty list if it is valid."""
    match = TITLE.fullmatch(title)
    if not match:
        return [
            "The title does not have the format type(scope): text (PUFFIN-n), "
            "for example: feat(server): send SMTP test mail with failure cause (PUFFIN-42)"
        ]
    found = []
    if match["type"] not in TYPES:
        found.append(f"Unknown type '{match['type']}'. Allowed: {', '.join(TYPES)}")
    if match["scope"] not in SCOPES:
        found.append(f"Unknown scope '{match['scope']}'. Allowed: {', '.join(SCOPES)}")
    return found


def main(argv):
    if len(argv) != 2:
        print(__doc__, file=sys.stderr)
        return 2
    title = argv[1]
    found = problems(title)
    if found:
        print(f"Invalid pull request title: {title}", file=sys.stderr)
        for problem in found:
            print(f"::error::{problem}" if os.environ.get("GITHUB_ACTIONS") else f"- {problem}", file=sys.stderr)
        print("See docs/developer-guide/conventions.md#pull-requests", file=sys.stderr)
        return 1
    print(f"Valid pull request title: {title}")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
