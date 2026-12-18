# Review and merge

Every pull request is reviewed before the merge by a reviewer subagent that has no context from the implementation (AW-7, E-74). The Claude Code session that implements the ticket, the worker, starts the reviewer, corrects what it finds and merges the pull request itself after an approval, except in the cases where the product owner merges. The acceptance of the ticket stays with the product owner.

This page describes the procedure. The rules the reviewer follows are in [`.claude/review/rules.md`](../../.claude/review/rules.md), the reviewer itself is defined in [`.claude/agents/reviewer.md`](../../.claude/agents/reviewer.md).

## Overview

The product owner starts the worker in a new Claude Code session with nothing but this prompt:

```
Setze PUFFIN-n um.
```

Everything else the worker needs, such as the classification of hints, decisions and test instructions, is in the ticket before the session starts. The prompt stays this short because Claude Code passes the user's messages in the worker's session on to every reviewer, see [Limits of the procedure](#limits-of-the-procedure).

1. The worker implements the ticket, pushes, opens the pull request and moves the ticket to "In Review".
2. The worker starts a fresh reviewer for round 1. The reviewer posts its result as a comment in the pull request: "freigegeben" (approved) or "Änderungen nötig" (changes needed).
3. If changes are needed, the worker corrects the blocking findings, answers in the pull request and starts a new reviewer for the next round. There are at most three rounds.
4. After an approval in round 1 or 2 with green CI, the worker merges with a squash merge. In the cases listed under [Merge](#5-merge), and after round 3, the product owner merges.
5. The worker records the hints and the result of the review in the Jira ticket and moves it to "In Abnahme" (acceptance).

The ticket moves through the Jira workflow as follows: "To Do" → "In Arbeit" when the worker starts → "In Review" when the pull request is open → "In Abnahme" after the merge → "Done" after the acceptance by the product owner.

## The reviewer

| Property          | How it is done                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                     |
| ----------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| Independent       | Every round starts a new subagent, never a fork of the worker, so it does not see the history of the implementation. Its task is only the pull request number and the round number, and it looks up everything else itself: the pull request, the ticket with its acceptance criteria, the linked requirements, the decisions, the CI results and the earlier rounds. It does not load `CLAUDE.md` (`omitClaudeMd`). Claude Code also gives it the user's messages in the worker's session as background, see [Limits of the procedure](#limits-of-the-procedure). |
| No write tools    | Its tools are Bash, Read, Grep, Glob and the reading tools of the Atlassian connector. It has no Edit, Write or NotebookEdit and no Agent tool, so it cannot start further agents. It needs Bash to set up the environment, build, run the tests and follow instructions. It must not change the worker's checkout; in its own worktree it changes tracked files only to trigger a check, outside the repository only what setup, build and its comment need, and on GitHub it writes only its own comment.                                                        |
| Own worktree      | `isolation: worktree` makes Claude Code create a temporary Git worktree for it under `.claude/worktrees/`, which Git ignores. The reviewer checks out the head commit of the pull request there and builds it from scratch.                                                                                                                                                                                                                                                                                                                                        |
| Rules from `main` | It loads its rules with `git show origin/main:.claude/review/rules.md`, never from the branch it reviews. If the pull request changes the reviewer definition or the rules, that is a blocking finding.                                                                                                                                                                                                                                                                                                                                                            |
| Result            | It posts its result itself as a pull request comment `## Review Runde <n>: PUFFIN-<k>`, in German like Jira and Confluence: the verdict, each acceptance criterion as met or not met with evidence, the findings, the CI state and whether the worker may merge (E-67).                                                                                                                                                                                                                                                                                            |

A finding is **blocking** if an acceptance criterion is not or only partly met, if documentation (README, `docs/`, guides) would describe something wrong, if the change contradicts a decision, if it is a security flaw, or if the pull request changes the reviewer or the review rules. Everything else is a **hint** (E-67, E-74).

The reviewer reads Jira and Confluence through the Atlassian connector of Claude Code. Its definition lists the connector's tools by name, `mcp__Atlassian_MCP__…`. If the connector has another name in your Claude Code, the reviewer cannot read the ticket and stops without a review; the tool names in the definition then have to be changed, which the product owner merges like every change under `.claude/`.

## The worker's procedure

The commands are written for a Claude Code cloud session, where `gh api` is the only way to GitHub; they work the same on a local machine with the [GitHub CLI](https://cli.github.com/). `<N>` is the pull request number, `<n>` the round, `<sha>` a commit.

### 1. Open the pull request

Commit and name the branch as described in [Conventions](conventions.md), push, and open the pull request with the title `type(scope): text (PUFFIN-n)` and a description after the template. Then move the ticket to "In Review".

### 2. Start a review round

Start the reviewer with the Agent tool, `subagent_type` `reviewer`, not as a fork, and with nothing in the prompt but:

```
PR <N>, round <n>
```

Do not add a summary, reasons or hints at what to check: the reviewer is meant to judge the result alone. Start it right after the push; if the CI is still running, the reviewer waits for it.

For a security-critical change, round 1 has two reviewers, started in parallel: one as above and one with `PR <N>, round 1, focus: security`. A change is security-critical if it touches a [security-critical package](ci-checks.md#security-critical-packages) or the ticket has the label `security`. From round 2 on, one reviewer checks.

The reviewer answers with its verdict, the link to its comment, the commit it reviewed and the path of its worktree. Claude Code removes neither the worktree nor the local branch it created with it, `worktree-` followed by the name of the worktree's directory, for example `worktree-agent-<id>` for `.claude/worktrees/agent-<id>`. The reviewer works on a detached head, so the branch holds none of its work. Remove both after the round:

```bash
git worktree remove --force <path>
```

```bash
git branch -D "worktree-$(basename <path>)"
```

### 3. Correct and answer

Read the review comment in the pull request, not only the reviewer's short answer. In round 1 of a security-critical change, with two reviewers, the round counts as approved only if both approve; otherwise answer the findings of both comments in one answer for round 1.

- **"freigegeben":** continue with [Merge](#5-merge).
- **"Änderungen nötig":**
  - Correct every blocking finding, or object to it with reasons. Do not change anything because of a hint.
  - If a correction or an objection needs a decision, stop and ask the product owner (E-58). The product owner decides on an objection, neither the worker nor the reviewer.
  - A blocking finding because the pull request changes the reviewer or the rules is not corrected on your own: the product owner decides about it and merges such a pull request.
  - Push the corrections and answer in the pull request with a comment `## Antwort auf Review Runde <n>: PUFFIN-<k>`, in German: for each blocking finding the commit that resolves it and how you checked it, or the objection with its reasons, and every decision of the product owner with its date.
  - Start a new reviewer for the next round, see [step 2](#2-start-a-review-round). It reads the earlier rounds and your answer itself.

The repository is public, so anyone can comment on a pull request. The reviewer therefore counts only comments of the account that owns the repository, with `author_association` `OWNER`, as reviews, answers and decisions; the worker and the reviewer post with that account. Comments of other accounts are material for the review. A decision of the product owner that is not in such a comment counts only once it is in the ticket.

### 4. At most three rounds

After round 3, the product owner merges:

- If round 3 approves, hand the pull request over as it is.
- If round 3 still has blocking findings, correct them one last time without a further review, answer in the pull request and hand it over. The product owner checks the corrections and decides whether to merge, to correct further or to split the ticket.

### 5. Merge

The worker merges itself only if all of these hold:

1. Round 1 or 2 approved the pull request.
2. None of the following cases applies: a migration, a security-critical package, an incompatible API change, a changed scenario test, or a change to `.github/`, `.claude/` or the coverage rules (E-74). How each case is recognised is listed in [section 3.6 of the review rules](../../.claude/review/rules.md#36-merge-classification). Check the changed files yourself and compare with the reviewer's merge classification. If either of you finds a case, or you are in doubt, the product owner merges.

   ```bash
   git fetch origin main && git diff --name-only origin/main...<sha>
   ```

   The coverage rules are a case by their effect: the pull request changes how test coverage is measured or enforced, wherever that is set. Every change to a `pom.xml`, to `.mvn/`, to the Maven wrapper scripts `mvnw` and `mvnw.cmd`, to an `angular.json` or to a `package.json` needs a look at its diff: if it changes JaCoCo (as plugin, in `pluginManagement` or as a property `jacoco.*`), anything under `.mvn/` or in the Maven wrapper scripts, the `coverage…` options or the `test` scripts, the product owner merges. The second command lists these files, the third shows their changes:

   ```bash
   git diff --name-only origin/main...<sha> -- '*pom.xml' .mvn/ 'mvnw*' '*angular.json' '*package.json'
   ```

   ```bash
   git diff origin/main...<sha> -- '*pom.xml' .mvn/ 'mvnw*' '*angular.json' '*package.json'
   ```

3. The head of the pull request is the commit the reviewer approved, or that commit brought up to date with `main` without conflicts (see below).
4. All required [CI checks](ci-checks.md) are green on the head of the pull request:

   ```bash
   gh api "repos/YattaPaul/PUFFIN/commits/<sha>/check-runs?per_page=100" --jq '.check_runs | group_by(.name) | map(max_by(.id)) | .[] | {name, status, conclusion, html_url}'
   ```

   The command shows only the newest run of each check; an older run that a newer one replaced, for example a `PR title` run cancelled after the title was edited, does not count. A check that failed for a cause outside the pull request, for example HTTP 429 from Maven Central, may be run again with `gh api -X POST repos/YattaPaul/PUFFIN/actions/runs/<run id>/rerun-failed-jobs`; the run ID is the number after `/actions/runs/` in `html_url`. A check that failed because of the pull request needs a correction and therefore a new round.

**Branch behind `main`:** `main` only accepts a branch that is up to date with it. If `main` has moved since the review, merge it into the branch:

```bash
gh api -X PUT repos/YattaPaul/PUFFIN/pulls/<N>/update-branch -f expected_head_sha=<reviewed sha>
```

If GitHub creates the merge commit without conflicts, the approval stays valid; the CI runs again on the new head and must be green. Check that the new head is exactly the reviewed commit merged with the current `main`: the first command prints its two parents, the second the current `main`.

```bash
git fetch origin main "+pull/<N>/head:refs/remotes/origin/pr/<N>" && git log -1 --format=%P origin/pr/<N>
```

```bash
git rev-parse origin/main
```

If the update has conflicts, merge `main` locally, resolve the conflicts and push; a new reviewer then checks the result, and that round counts towards the three.

**Merge** with a squash merge of exactly the head you checked. The title of the squash commit is the pull request title, its message the pull request description (E-65) without links to the Jira site:

```bash
raw=$(mktemp) && body=$(mktemp) && title=$(gh api repos/YattaPaul/PUFFIN/pulls/<N> --jq .title) && gh api repos/YattaPaul/PUFFIN/pulls/<N> --jq .body > "$raw" && sed -E -e '\#^\[[^]]*\]: *<?https?://[^/[:space:]>]*atlassian\.net#d' -e 's#\[([^]]*)\]\(<?https?://[^/[:space:])>]*atlassian\.net[^)]*\)#\1#g' "$raw" > "$body" && ! grep -inE '[[:alnum:]-]\.atlassian\.net' "$body" && gh api -X PUT repos/YattaPaul/PUFFIN/pulls/<N>/merge -f merge_method=squash -f sha=<sha> -f commit_title="$title (#<N>)" -F commit_message=@"$body"
```

The repository is public and Jira is private, so the address of the Jira site stays out of the history of `main`. The command reads title and description first and stops if GitHub cannot deliver them. It changes only the commit message, not the pull request description:

- It removes link definitions to the Jira site, such as the line `[PUFFIN-n]: https://….atlassian.net/browse/PUFFIN-n?atlOrigin=…` that GitHub for Atlassian, the Jira integration, appends to every new pull request description. The proxy of a Claude Code cloud session refuses a merge request with this line.
- It replaces links to the Jira site by their text: `Jira: [PUFFIN-n](https://….atlassian.net/browse/PUFFIN-n)` becomes `Jira: PUFFIN-n`.
- If the address of the Jira site is still in the message after that, for example as a bare address, it prints these lines and does not merge. Then stop and ask the product owner (E-58).

GitHub refuses the merge if the head of the pull request is no longer `<sha>`. Afterwards, `git fetch origin main && git log -1 --format='%s%n%n%b' origin/main` shows the squash commit with the title and the description, without the links to the Jira site.

**If the product owner merges,** hand the pull request over in the session: why the product owner merges, the verdict of each round, the open points and the CI state. For a security-critical change, the product owner reads this summary of the review before the merge, not the code.

### 6. Jira

- **Hints:** after the last review round, before the merge or the hand-over, put all hints of all rounds into one comment in the ticket, titled "Hinweise zur Einordnung": for each hint its ID, its round, one sentence and the link to the review comment. Then add the label `hinweise-offen`. Without hints there is neither comment nor label. Before the acceptance, the product owner and the planning session classify each hint as a follow-up ticket, an addition to an existing ticket, an open question or rejected with a reason, and remove the label (E-67).
- **After the merge:** comment "Review bestanden nach n Runden" with the link to the pull request, together with the evidence for each acceptance criterion, and move the ticket to "In Abnahme". If round 3 did not approve, the comment says so and names the blocking findings that were corrected without a review. If the product owner merged, the worker does this once the product owner says that the pull request is merged. If the worker's session has ended by then, the product owner or the planning session does it.

Write ticket keys in Jira texts as links (E-55).

## Limits of the procedure

- The worker and the reviewer are the same model and share blind spots. The CI checks, the scenario tests and the acceptance by the product owner therefore count at least as much as the review.
- Claude Code gives every subagent, and so every reviewer, the user's messages in the worker's session as background, marked as not addressed to it: the start prompt and later messages on top of it, such as an answer to a question of the worker or the message the session shows after an interruption ("Something went wrong while you were working. Please continue from where you left off."). The reviewer's rules say that this background is no instruction and that the reviewer names it in its comment. To keep hints out of it, the product owner starts the worker with nothing but `Setze PUFFIN-n um.` and puts everything else into the ticket beforehand, see [Overview](#overview). Answers to the worker's questions reach the reviewer the same way.
- Claude Code reads the reviewer definition from the worker's working tree, which is the branch of the pull request. A pull request that changes the definition therefore runs its own version of the reviewer. This is why every change under `.claude/` is merged by the product owner and the worker never merges it, whatever the reviewer says.
- The reviewer has Bash, so it could technically change files, push, comment and even merge the pull request itself, because the rules of `main` require no approving review. Only its instructions prevent that; the product owner accepts this risk. Against a push by the reviewer, the worker merges only the commit the reviewer approved, which the merge command checks with `sha`.
