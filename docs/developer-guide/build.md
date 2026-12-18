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

The generated API client of the web client uses the relative path `/api/v1`, so it calls the server on the web client's own address. Setting a different server address at runtime, when the web client container starts, is planned but not built yet.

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
