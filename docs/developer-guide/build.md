# Build and test

The repository is a monorepo. The root `pom.xml` builds the API specification, the admin SPA and the server. The web client is built with npm on its own, because it is installed and updated separately from the server (E-30).

Set up your machine first, see [Environment](environment.md).

## Server, API specification and admin SPA

```bash
./mvnw verify
```

This runs, in this order:

1. **API specification** (`api/`): validates `api/openapi.yaml`.
2. **Admin SPA** (`admin-spa/`): `npm ci`, generates the TypeScript API client, builds the application and runs its tests with Vitest, which also measures their coverage.
3. **Server** (`server/`): generates the API interfaces from the specification, compiles, runs the unit tests, builds the server package, runs the integration tests, writes the coverage report and checks the branch and line coverage of the security-critical packages.

The result is `server/target/puffin-server-<version>.jar`, with the admin SPA inside.

Generated code is not committed. Maven writes the server interfaces to `server/target/generated-sources/openapi`, npm writes the TypeScript clients to `admin-spa/src/generated/api` and `webclient/src/generated/api`. The npm scripts run the OpenAPI Generator from a jar that they download once to `~/.cache/openapi-generator-cli`, outside `node_modules`, so `npm ci` does not delete it.

### Unit tests and integration tests

| Kind              | Naming      | Run by                                                                   | Needs                                                                 |
| ----------------- | ----------- | ------------------------------------------------------------------------ | --------------------------------------------------------------------- |
| Unit tests        | `*Test`     | Surefire, in phase `test`                                                | Nothing besides the build                                             |
| Admin SPA tests   | `*.spec.ts` | Vitest, in phase `test`                                                  | Nothing besides the build                                             |
| Integration tests | `*IT`       | Failsafe, in phase `integration-test`, after the server package is built | A running Docker daemon; they start PostgreSQL 18 with Testcontainers |

Skipping tests:

- **`-DskipTests` does not skip the integration tests.** `./mvnw verify -DskipTests` skips the unit tests and the admin SPA tests, but the integration tests still run.
- **`-DskipITs` skips only the integration tests**, for example on a machine without Docker: `./mvnw verify -DskipITs`.
- Both together skip all tests: `./mvnw verify -DskipTests -DskipITs`.
- `./mvnw package -DskipTests` builds the server package without any test, because Maven stops before the integration tests.

The integration tests run against PostgreSQL 18, the newest supported version. To run them against another supported version (16 to 18, E-64), set its major version:

```bash
./mvnw verify -Dpuffin.it.postgres.version=16
```

### Coverage

The build measures the coverage of the tests that ran: JaCoCo for the server, unit and integration tests together, and Vitest for the admin SPA. Each run of the server's unit or integration tests replaces their coverage data from the previous build, so a removed test shows in the next build, also without `clean`. Tests that a build skips (`-DskipTests`, `-DskipITs`) keep their data from the previous build, and the report and the rule for security-critical packages use it. Without any data from the integration tests, for example with `./mvnw clean verify -DskipITs`, the server's coverage is lower than in the CI, so the rule for security-critical packages can fail locally although it passes there. `./mvnw clean verify` measures the same way as the CI. The reports, the coverage rules and the list of security-critical packages are described in [CI checks](ci-checks.md#coverage-rules).

## Web client

```bash
cd webclient
npm ci
npm run build
npm test -- --watch=false
```

`npm run build` fails if the build output contains a fixed server address such as `https://host`, `//host`, `host:port` or `IP:port`. `npm test` writes a coverage report to `coverage/webclient/` and also runs the tests of this check (`scripts/*.test.mjs`).

The server address is not part of the build. When the web client starts in the browser, it reads `config.json` next to its `index.html` (`src/app/runtime-config.ts`). With a `serverUrl` there, it calls the API under that address; without one, under `/api/v1` on its own address. `public/config.json` is empty, so `npm start` and a plain `npm run build` call the API on the web client's own address.

### Container image

The image serves the build output with nginx as an unprivileged user (`Dockerfile`, `docker/`). When the container starts, `docker/40-puffin-runtime-config.sh` writes `config.json` and the Content-Security-Policy from `PUFFIN_SERVER_URL`. Build the web client first; the image takes `dist/webclient/browser/` as it is:

```bash
cd webclient
npm run build
docker build --tag puffin-webclient:dev .
```

How to run it and its settings are described in the [configuration reference](../configuration/#web-client).

`npm run test:image` builds the image from the current build output and tests it with Docker (`docker/image.test.mjs`): `config.json` and the Content-Security-Policy with and without `PUFFIN_SERVER_URL`, the security headers on every kind of response, nginx without root rights, and that an invalid server address stops the container. It needs `npm run build` before and a running Docker daemon.

## Run the server locally

1. Create a user and a database in your local PostgreSQL. This needs a PostgreSQL superuser, on most Linux systems the system user `postgres`:

   ```bash
   sudo -u postgres createuser --pwprompt puffin
   sudo -u postgres createdb --owner puffin puffin
   ```

   If your own account is a PostgreSQL superuser, for example with Homebrew on macOS, leave out `sudo -u postgres`.

2. Build the server package (`./mvnw verify`, or `./mvnw package -DskipTests` without tests).

3. Start the server. The database connection has no defaults and comes from the environment:

   ```bash
   export SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5432/puffin
   export SPRING_DATASOURCE_USERNAME=puffin
   export SPRING_DATASOURCE_PASSWORD='<your password>'
   java -jar server/target/puffin-server-0.1.0-SNAPSHOT.jar
   ```

   On startup, Flyway brings the database schema up to date. All settings are listed in the [configuration reference](../configuration/).

4. Check that it runs:

   - Health: `curl http://localhost:8080/actuator/health` answers with `"status":"UP"`
   - Version: `curl http://localhost:8080/api/v1/version` answers with `{"serverVersion":"0.1.0-SNAPSHOT","apiVersions":["v1"],"specVersion":"1.0.0"}`
   - Admin SPA: <http://localhost:8080/admin/>

To work on a user interface with live reload, start the Angular dev server in its directory with `npm start`. The web client then runs on <http://localhost:4200/>, the admin SPA on <http://localhost:4200/admin/>.
