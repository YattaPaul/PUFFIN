# Developer guide

How to set up a machine, build and test Puffin, and the conventions for code, commits and pull requests. The commands in this guide are written for Linux; on other systems, adapt them yourself (E-71).

| Page                                | Content                                                                                              |
| ----------------------------------- | ---------------------------------------------------------------------------------------------------- |
| [Environment](environment.md)       | Tools and versions, setup on a local machine and in a Claude Code cloud session                      |
| [Build and test](build.md)          | Building with Maven and npm, unit and integration tests, skipping tests, running the server locally  |
| [Conventions](conventions.md)       | Language, branches, commits, pull requests, changing the API, documentation                          |
| [API guideline](api-guideline.md)   | Versions of the API, compatible and incompatible changes                                             |
| [CI checks](ci-checks.md)           | Checks on every pull request, coverage rules, security-critical packages, running the checks locally |
| [Review and merge](review.md)       | How the reviewer subagent checks each pull request, correcting in rounds, who merges, Jira           |
| [Scenario tests](scenario-tests.md) | End-to-end tests of the most important functions. Not written yet.                                   |

New to the code? Start with the [architecture overview](../architecture/), then set up your [environment](environment.md) and run `./mvnw verify`.
