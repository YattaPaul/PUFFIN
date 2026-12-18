# CLAUDE.md

Guidance for Claude Code sessions in this repository. It points to the project's rules instead of repeating them.

## Where things are decided

Puffin is planned in Confluence (space `PUFFIN`) and Jira (project `PUFFIN`). Both are private. Read there before you implement:

- **Confluence page "Arbeitsweise"** and its subpages: how tickets, versions, branches, tests, reviews and acceptance work (the rules AW-n).
- **Confluence page "Entscheidungen"**: every decision E-xx with its reasons. Read the decisions your ticket refers to.
- **The Jira ticket**: goal, acceptance criteria (AK-n) and what is out of scope, and in its comments the classification of hints, decisions and test instructions.

Paul starts an implementation session with nothing but `Setze PUFFIN-n um.`, so everything else is in the ticket. The prompt stays this short because Claude Code passes the user's messages in the session on to every reviewer as background (see `docs/developer-guide/review.md`).

Planning stays in Confluence and Jira (E-58). Do not record decisions, open questions or new tickets yourself, and do not change ticket descriptions. Report them to Paul with a proposal and the reasons. An implementation session moves its own story through the Jira workflow and comments the evidence for each acceptance criterion.

## Rules for working in this repository

- **AW-13 Language:** code, code comments, commit messages and `docs/` in English. Comment only what the code cannot say itself. Confluence and Jira stay German.
- **AW-4 Commits:** Conventional Commits with the component as scope and the Jira key, see "Versionierung und Releases".
- **AW-5 Branches and merges:** one short-lived branch per ticket, changes reach `main` only through a pull request with squash merge, see "Branches und Merges". Never push to `main`.
- **Branch names** follow the scheme on "Branches und Merges", for a story `feature/PUFFIN-n-<short>`, also when the Claude Code session prescribes a different branch name.
- **E-74 Review and merge:** a reviewer subagent checks each pull request, and you merge it yourself after an approval unless Paul has to, see [Review and merge](#review-and-merge) below.
- **E-53 Security:** findings may be discussed openly in pull requests, commits and issues. Real credentials (tokens, passwords, keys) never go into the repository, logs or comments. This repository and this file are public, so no internal host names either.
- **E-55 Jira links:** write ticket keys in Jira texts as links.

## Review and merge

Every pull request is reviewed by the subagent `reviewer` before the merge (AW-7, E-74). The procedure with its commands is in `docs/developer-guide/review.md`, the reviewer's rules in `.claude/review/rules.md`. In short:

1. Push, open the pull request and move the ticket to "In Review".
2. Start a fresh `reviewer` subagent, never a fork, with nothing in the prompt but `PR <N>, round <n>`. For a security-critical change, round 1 has a second reviewer with `PR <N>, round 1, focus: security`. It posts its result in the pull request.
3. If it finds blocking findings, correct each one or object with reasons, answer in the pull request and start a new reviewer for the next round. Change nothing because of a hint. If a correction or an objection needs a decision, stop and ask Paul (E-58). At most 3 rounds: after round 3 Paul merges, after one last correction without review if round 3 still found blocking findings.
4. If round 1 or 2 approves and the CI is green on the head of the pull request, merge it yourself with a squash merge, using the command in `review.md`, which keeps links to the Jira site out of the commit message. Paul merges instead if the pull request has a migration, touches a security-critical package or its ticket has the label `security`, changes the API incompatibly, changes scenario tests, or changes `.github/`, `.claude/` or the coverage rules.
5. Put all hints of all rounds into one Jira comment "Hinweise zur Einordnung" and add the label `hinweise-offen`. After the merge, comment "Review bestanden nach n Runden" with the link to the pull request and move the ticket to "In Abnahme".

## Building

See the developer guide in `docs/developer-guide/`: `./mvnw verify` builds and tests the API specification, the admin SPA and the server. The web client is built with npm in `webclient/`. Change `api/openapi.yaml` before the code that implements or uses it. In a Claude Code cloud session, set up Java 25, `JAVA_HOME` and the Docker daemon as described in `docs/developer-guide/environment.md` first.
