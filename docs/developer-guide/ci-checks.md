# CI checks

Every pull request to `main` is checked in GitHub Actions (E-41: GitHub Actions is the CI). A pull request can be merged only when all checks below are green (AW-5). Each check also runs on your machine, see [Run the checks locally](#run-the-checks-locally).

The checks are defined in two workflows:

- [`.github/workflows/ci.yml`](../../.github/workflows/ci.yml) runs build, tests and coverage rules on every push to a pull request and on every push to `main`. A new push to a pull request cancels the run that is still going for an older push.
- [`.github/workflows/pr-title.yml`](../../.github/workflows/pr-title.yml) checks the pull request title when the pull request is opened, updated or its title is edited.

No job uses secrets, and each job has only the rights it needs, so pull requests from forks are checked the same way.

## The checks

| Check (name on GitHub)                             | What runs                                                                                                                                                                                                                                                                                                                                                                                                                    | It fails when                                                                                                                                                |
| -------------------------------------------------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| `Server (PostgreSQL 16)`, `Server (PostgreSQL 18)` | `./mvnw verify`, once with the integration tests against PostgreSQL 16 and once against 18, the oldest and the newest supported version (E-64). This validates the API specification, builds and tests the admin SPA, compiles the server against the generated API interfaces, runs the unit tests, the contract tests and the integration tests, and checks the [security-critical packages](#security-critical-packages). | the build, a test or the coverage rule for security-critical packages fails                                                                                  |
| `Web client`                                       | `npm ci`, `npm run build`, `npm test` and `npm run test:image` in `webclient/`. The web client is not part of the Maven build, because it is released on its own (E-30). The build generates the web client's API client from `api/openapi.yaml`, so a change to the specification that breaks the web client fails here. `npm run test:image` builds the container image and tests it with Docker.                          | the build or a test fails, the build output contains a fixed server address, or the container image does not start, lacks a security header or runs as root  |
| `Coverage`                                         | The [coverage rules](#coverage-rules) on the reports of the two jobs above.                                                                                                                                                                                                                                                                                                                                                  | less than 80 % of the new and changed lines are covered, or the total line coverage of a component dropped by more than 0.5 percentage points against `main` |
| `PR title`                                         | Checks the title format `type(scope): text (PUFFIN-n)` (E-61). With a squash merge, the title becomes the commit title on `main`; the types and scopes are listed in [Conventions](conventions.md#commits).                                                                                                                                                                                                                  | the title does not have this format, or its type or scope is not in the lists                                                                                |

**Contract tests** check that the server and the clients match the API specification (E-32):

- The server's responses are checked against the specification with `ApiContract`: in the contract test of each operation, for example `VersionControllerTest`, and on the running server in `ServerStartupIT`. Any difference fails the test, such as a status or content type that the specification does not define, a missing required field or a field that it does not define. `ApiContractTest` shows this with deviating responses.
- The server interfaces are generated from the specification, and `GeneratedApiImplementationTest` and `GeneratedApiMatchesSpecificationTest` check that every operation is implemented and that no generated code from an older specification is left. `GeneratedModelSerializationTest` checks the JSON of generated models.
- The TypeScript clients of both SPAs are generated from the same specification on every build: client code that no longer matches it does not compile.

How these fit together is described in [Changing the API](conventions.md#changing-the-api); which changes of the specification are compatible is set out in the [API guideline](api-guideline.md).

On a push to `main`, `ci.yml` runs again. Its `Coverage` job then keeps the summary of the total coverage as the artifact `coverage-summary`, which pull requests compare against.

## Coverage rules

These are the rules of AW-6. All of them measure line coverage; the rule for security-critical packages measures branches as well.

| Rule                             | Value                                                                       | Measured with                                                                                                              |
| -------------------------------- | --------------------------------------------------------------------------- | -------------------------------------------------------------------------------------------------------------------------- |
| New and changed code             | at least 80 % of the lines the pull request adds or changes                 | [diff-cover](https://github.com/Bachmann1234/diff_cover) on the diff against the base branch, over all components together |
| Total coverage of each component | must not drop by more than 0.5 percentage points                            | the summary of the last green run on `main`, compared per component: server, admin SPA, web client                         |
| Security-critical packages       | at least 90 % branch coverage and 90 % line coverage in each package (E-73) | the JaCoCo check in the server build, see [below](#security-critical-packages)                                             |

What is measured:

- **Server:** JaCoCo measures unit tests and integration tests together.
- **Admin SPA and web client:** Vitest measures the unit and component tests (v8 coverage) of all files under `src/`.

What is not measured (AW-6, E-73): code generated from the specification (the server's `io.github.yattapaul.puffin.server.api.model` and the SPAs' `src/generated/`), the bootstrap code (`PuffinServerApplication`, `main.ts`), the SPAs' `app.config.ts`, which only holds configuration, the build and CI scripts (`.github/scripts/` and the `scripts/` folder of a component, today `webclient/scripts/`), and test code. The scripts still need tests (E-73): the `Coverage` job runs the tests in `.github/scripts/`, and `npm test` in `webclient/` runs those in `webclient/scripts/`. The start script of the web client's container image, in `webclient/docker/`, is not measured either; `npm run test:image` tests it.

Only lines with coverage data count for new and changed code. Changes to tests, documentation, configuration files or the specification therefore do not count; a pull request without such lines passes.

If there is no green run on `main` yet, or the summary of the last green run has expired after 90 days, the total coverage is not compared. The `Coverage` job then shows a warning that names the reason, and passes. Any other error while fetching the summary fails the job, for example a failed download or a green run without a summary, so that a drop in coverage cannot pass unnoticed. Run the job again once the cause is gone.

Negative tests for every error case of security-critical code (AW-6) cannot be measured; the review checks them.

## Security-critical packages

Code in these packages needs at least 90 % branch coverage and 90 % line coverage, or the server build fails (AW-6, E-73). They hold the security-critical areas: sign-in, sessions, passwords and their reset, confirmation and setup codes, SMTP credentials and, from MVP-3, cryptography.

| Package                                    | Area                                                                       |
| ------------------------------------------ | -------------------------------------------------------------------------- |
| `io.github.yattapaul.puffin.server.auth`   | sign-in, sessions, passwords and their reset, confirmation and setup codes |
| `io.github.yattapaul.puffin.server.crypto` | cryptography (from MVP-3)                                                  |
| `io.github.yattapaul.puffin.server.mail`   | SMTP credentials and mail sending (E-22)                                   |

There is no code in these packages yet. The rule applies to each package and to each of its subpackages on its own, for example also to `…server.auth.session`. For code without branches, only the line coverage counts. The rule only sees code in these packages, so code for these areas belongs there.

The list is the rule `check-security-critical-packages` in [`server/pom.xml`](../../server/pom.xml). To change it, change the rule and this table in the same pull request.

If the rule fails, the build log names the package and what is missing:

```
[WARNING] Rule violated for package io.github.yattapaul.puffin.server.auth: branches covered ratio is 0.50, but expected minimum is 0.90
[WARNING] Rule violated for package io.github.yattapaul.puffin.server.mail: lines covered ratio is 0.00, but expected minimum is 0.90
```

## Coverage reports

After a build, open the HTML reports in a browser:

| Component  | Report                                    | Written by                                     |
| ---------- | ----------------------------------------- | ---------------------------------------------- |
| Server     | `server/target/site/jacoco/index.html`    | `./mvnw verify`                                |
| Admin SPA  | `admin-spa/coverage/admin-spa/index.html` | `./mvnw verify`, or `npm test` in `admin-spa/` |
| Web client | `webclient/coverage/webclient/index.html` | `npm test` in `webclient/`                     |

In GitHub Actions, the run's summary page has the same reports as the artifacts `coverage-server`, `coverage-admin-spa` and `coverage-webclient`. The summary of the `Coverage` job lists the uncovered new and changed lines and compares the total coverage with `main`.

## Run the checks locally

Set up your machine first, see [Environment](environment.md); the integration tests and the test of the web client's container image need a running Docker daemon. All commands run from the repository root.

1. **Server (PostgreSQL 18) and admin SPA**, including the rule for security-critical packages:

   ```bash
   ./mvnw verify
   ```

2. **Server (PostgreSQL 16):** the same with the integration tests against PostgreSQL 16:

   ```bash
   ./mvnw verify -Dpuffin.it.postgres.version=16
   ```

3. **Web client:**

   ```bash
   (cd webclient && npm ci && npm run build && npm test -- --watch=false && npm run test:image)
   ```

4. **Coverage**, after steps 1 and 3, which write the reports. The coverage rules need Python 3.11 or later and diff-cover. Install diff-cover once into a virtual environment, here `~/.venvs/puffin-ci`. `.github/scripts/requirements.txt` pins diff-cover and all its dependencies with their hashes, and pip installs nothing that does not match:

   ```bash
   python3 -m venv ~/.venvs/puffin-ci && ~/.venvs/puffin-ci/bin/pip install --require-hashes -r .github/scripts/requirements.txt
   ```

   On Ubuntu, `python3 -m venv` needs the package `python3-venv`.

   New and changed code, compared with `main` on GitHub. Fetch it first, so that the comparison uses the current `main`; uncommitted changes count as well:

   ```bash
   git fetch origin main && ~/.venvs/puffin-ci/bin/python .github/scripts/coverage_rules.py new-code
   ```

   It prints the uncovered lines of each changed file and fails below 80 %.

   Total coverage: compare the summary of your branch with a summary of `main`, in `coverage-baseline/coverage-summary.json`. Get the summary of `main` in one of two ways:

   - Download the summary of the last green run on `main` with the [GitHub CLI](https://cli.github.com/), logged in with `gh auth login`. `gh run list --repo YattaPaul/PUFFIN --workflow ci.yml --branch main --event push --status success --limit 1` shows the run's ID:

     ```bash
     gh run download <run ID> --repo YattaPaul/PUFFIN --name coverage-summary --dir coverage-baseline
     ```

   - Or build `main` yourself in a separate worktree next to your clone, so that the reports of your branch stay as they are. Create the worktree:

     ```bash
     git fetch origin main && git worktree add ../puffin-main origin/main
     ```

     In `../puffin-main`, run steps 1 and 3. Then, back in your clone, write the summary of `main` from the worktree's reports:

     ```bash
     python3 .github/scripts/coverage_rules.py summary --root ../puffin-main --output coverage-baseline/coverage-summary.json
     ```

     Remove the worktree when you no longer need it, with `git worktree remove ../puffin-main`.

   Then, in your clone, write the summary of your branch and compare:

   ```bash
   python3 .github/scripts/coverage_rules.py summary --output coverage-summary.json && python3 .github/scripts/coverage_rules.py compare --baseline coverage-baseline/coverage-summary.json --current coverage-summary.json
   ```

   The reports of your branch must come from steps 1 and 3 on your branch's current state. `summary` and `compare` need no packages besides Python. Git ignores `coverage-baseline/` and `coverage-summary.json`.

5. **PR title:**

   ```bash
   python3 .github/scripts/check_pr_title.py "feat(server): send SMTP test mail with failure cause (PUFFIN-42)"
   ```

The tests of the CI scripts run with `python3 -m unittest discover --start-directory .github/scripts`.

## When a check fails

- **`Server (…)` or `Web client`:** the job log names the failing step and test. Run the same command locally, see above.
- **A download fails**, for example `wget: Failed to fetch https://repo1.maven.org/…` or HTTP 429: Maven Central limits the number of downloads. The server jobs try to download Maven three times. The jobs keep Maven, the Maven dependencies, the npm packages and the OpenAPI Generator jar in GitHub's cache between runs, but a new pull request can use only what runs on `main` have cached. Run the failed job again.
- **Rule for security-critical packages:** the log line `Rule violated for package …` names the package and its branch or line coverage. Add tests for the uncovered branches and lines, see the server's coverage report.
- **`Coverage`:** the job summary shows which rule failed. For new and changed code it lists each file with its uncovered lines; for the total coverage it shows the change per component.
- **`PR title`:** the job log says what is wrong with the title. Edit the title; the check runs again.

## Settings on GitHub

The repository settings, not the workflows, make the checks required: `main` is protected, and a pull request can be merged only as a squash merge, when its branch is up to date with `main` and all checks above are green (AW-5). Up to date means that the checks ran against the current `main`, so two pull requests that are green on their own cannot break `main` together. The squash commit takes the pull request title and description (E-65). These are only the defaults of the merge dialog: do not change the title there, because the `PR title` check sees only the title of the pull request. The product owner maintains these settings. A check that is renamed in a workflow must be renamed in the required checks too; until then, pull requests wait for the old name.
