import io
import os
import unittest
from contextlib import redirect_stderr, redirect_stdout
from unittest import mock

from check_pr_title import SCOPES, TYPES, main, problems


class CheckPrTitleTest(unittest.TestCase):
    def test_accepts_the_example_from_the_conventions(self):
        self.assertEqual(problems("feat(server): send SMTP test mail with failure cause (PUFFIN-42)"), [])

    def test_accepts_every_type_and_scope(self):
        for type_ in TYPES:
            for scope in SCOPES:
                with self.subTest(type=type_, scope=scope):
                    self.assertEqual(problems(f"{type_}({scope}): change something (PUFFIN-1)"), [])

    def test_accepts_an_incompatible_change(self):
        self.assertEqual(problems("feat(api)!: remove the server time endpoint (PUFFIN-7)"), [])

    def test_rejects_unknown_type_and_scope(self):
        found = problems("feature(backend): add something (PUFFIN-3)")
        self.assertEqual(len(found), 2)
        self.assertIn("Unknown type 'feature'", found[0])
        self.assertIn("Unknown scope 'backend'", found[1])

    def test_rejects_titles_that_break_the_format(self):
        for title in (
            "feat(server): send SMTP test mail",
            "feat(server): send SMTP test mail PUFFIN-42",
            "feat(server): send SMTP test mail (PUFFIN-42) (#7)",
            "feat(server): send SMTP test mail (JIRA-42)",
            "feat(server): send SMTP test mail (PUFFIN-0)",
            "feat(server): send SMTP test mail (puffin-42)",
            "feat(server):send SMTP test mail (PUFFIN-42)",
            "feat(server):  send SMTP test mail (PUFFIN-42)",
            "feat(server): (PUFFIN-42)",
            "feat: send SMTP test mail (PUFFIN-42)",
            "feat(server, api): send SMTP test mail (PUFFIN-42)",
            "Feat(server): send SMTP test mail (PUFFIN-42)",
            " feat(server): send SMTP test mail (PUFFIN-42)",
            "Send SMTP test mail",
            "",
        ):
            with self.subTest(title=title):
                self.assertEqual(len(problems(title)), 1)
                self.assertIn("does not have the format", problems(title)[0])

    def test_exit_code_tells_valid_from_invalid(self):
        environment = {k: v for k, v in os.environ.items() if k != "GITHUB_ACTIONS"}
        self.enterContext(mock.patch.dict(os.environ, environment, clear=True))
        self.enterContext(redirect_stdout(io.StringIO()))
        self.enterContext(redirect_stderr(io.StringIO()))

        self.assertEqual(main(["check_pr_title.py", "ci(repo): add the CI pipeline (PUFFIN-11)"]), 0)
        self.assertEqual(main(["check_pr_title.py", "Add the CI pipeline"]), 1)
        self.assertEqual(main(["check_pr_title.py"]), 2)


if __name__ == "__main__":
    unittest.main()
