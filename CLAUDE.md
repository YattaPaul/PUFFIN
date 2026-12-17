# CLAUDE.md

Guidance for Claude Code sessions in this repository. It points to the project's rules instead of repeating them.

## Where things are decided

Puffin is planned in Confluence (space `PUFFIN`) and Jira (project `PUFFIN`). Both are private. Read there before you implement:

- **Confluence page "Arbeitsweise"** and its subpages: how tickets, versions, branches, tests, reviews and acceptance work (the rules AW-n).
- **Confluence page "Entscheidungen"**: every decision E-xx with its reasons. Read the decisions your ticket refers to.
- **The Jira ticket**: goal, acceptance criteria (AK-n) and what is out of scope.

Planning stays in Confluence and Jira (E-58). Do not record decisions, open questions or new tickets yourself, and do not change ticket descriptions. Report them to Paul with a proposal and the reasons. An implementation session moves its own story through the Jira workflow and comments the evidence for each acceptance criterion.

## Rules for working in this repository

- **AW-13 Language:** code, code comments, commit messages and `docs/` in English. Comment only what the code cannot say itself. Confluence and Jira stay German.
- **AW-4 Commits:** Conventional Commits with the component as scope and the Jira key, see "Versionierung und Releases".
- **AW-5 Branches and merges:** one short-lived branch per ticket, changes reach `main` only through a pull request with squash merge, see "Branches und Merges". Never push to `main`.
- **Branch names** follow the scheme on "Branches und Merges", for a story `feature/PUFFIN-n-<short>`, also when the Claude Code session prescribes a different branch name.
- **E-56 Reviews:** until CI (PUFFIN-11) and Claude Ship (PUFFIN-16) are set up, a separate review session checks each pull request as described on "Tests, Review und Abnahme", and Paul merges.
- **E-53 Security:** findings may be discussed openly in pull requests, commits and issues. Real credentials (tokens, passwords, keys) never go into the repository, logs or comments. This repository and this file are public, so no internal host names either.
- **E-55 Jira links:** write ticket keys in Jira texts as links.

## Building

See the developer guide in `docs/developer-guide/`: `./mvnw verify` builds and tests the API specification, the admin SPA and the server. The web client is built with npm in `webclient/`. Change `api/openapi.yaml` before the code that implements or uses it. In a Claude Code cloud session, set up Java 25, `JAVA_HOME` and the Docker daemon as described in `docs/developer-guide/environment.md` first.
