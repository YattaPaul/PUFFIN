# Puffin

Puffin is an end-to-end encrypted chat system: a server, a web client and, later, Android, iOS and desktop clients.

**Puffin is a reference project.** It shows how a product is planned, built, reviewed and released in a traceable way. It runs on test environments only and is not intended for production use.

## Status

Work on MVP-1 (server foundation and accounts) is in progress. The repository contains the project skeleton: server, API specification, admin SPA and web client. Features follow story by story.

## Repository layout

| Directory    | Content                                                                                                                                                              |
| ------------ | -------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `api/`       | OpenAPI specification `openapi.yaml`, the contract between server and clients. Server interfaces and TypeScript clients are generated from it, never written by hand. |
| `server/`    | Spring Boot server (Java 25): REST API under `/api/v1`, Flyway migrations, health endpoint. Its package also contains the admin SPA.                                  |
| `admin-spa/` | Admin user interface (Angular). Built by Maven and served by the server under `/admin/`.                                                                             |
| `webclient/` | Chat web client (Angular). Built separately with npm and released on its own.                                                                                         |

The root `pom.xml` builds `api`, `admin-spa` and `server`. The web client is not part of the Maven build because it is installed and updated separately from the server.

Generated code is not committed. Maven writes the server interfaces to `server/target/generated-sources/openapi`, npm writes the TypeScript clients to `admin-spa/src/generated/api` and `webclient/src/generated/api`.

## Prerequisites

- Java 25, an OpenJDK build such as Eclipse Temurin
- Node.js LTS (22.22 or newer, 24.15 or newer, or 26)
- Docker, for the integration tests (they start PostgreSQL with Testcontainers)
- PostgreSQL 16 or newer, to run the server locally

Maven itself is not needed: the Maven wrapper `./mvnw` (`mvnw.cmd` on Windows) downloads the right version.

## Build and test

Server, API specification and admin SPA:

```bash
./mvnw verify
```

This validates `api/openapi.yaml`, builds and tests the admin SPA with npm, generates the server interfaces, and runs the server's unit tests and integration tests. The result is `server/target/puffin-server-<version>.jar`, with the admin SPA inside.

Web client:

```bash
cd webclient
npm ci
npm run build
npm test -- --watch=false
```

`npm run build` fails if the build output contains a fixed server address. The web client gets the server address at runtime.

### Changing the API

Change `api/openapi.yaml` first, then the code. The build fails as long as the code does not match the specification:

- An operation the server does not implement does not compile.
- An API interface without a controller fails `GeneratedApiImplementationTest`.
- Client code that uses a changed or removed part of the API does not compile.

## Run locally

1. Create a database and a user in your local PostgreSQL:

   ```bash
   createuser --pwprompt puffin
   createdb --owner puffin puffin
   ```

2. Build the server package (`./mvnw verify`, or `./mvnw package -DskipTests` without tests).

3. Start the server. The database connection has no defaults and comes from the environment:

   ```bash
   export SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5432/puffin
   export SPRING_DATASOURCE_USERNAME=puffin
   export SPRING_DATASOURCE_PASSWORD='<your password>'
   java -jar server/target/puffin-server-0.1.0-SNAPSHOT.jar
   ```

   On startup, Flyway brings the database schema up to date.

4. Check that it runs:

   - Health: `curl http://localhost:8080/actuator/health` answers with `"status":"UP"`
   - Admin SPA: <http://localhost:8080/admin/>

To work on a user interface with live reload, start the Angular dev server in its directory with `npm start`. The web client then runs on <http://localhost:4200/>, the admin SPA on <http://localhost:4200/admin/>.

| Variable                     | Purpose                                                      |
| ---------------------------- | ------------------------------------------------------------ |
| `SPRING_DATASOURCE_URL`      | JDBC URL of the PostgreSQL database                          |
| `SPRING_DATASOURCE_USERNAME` | Database user                                                |
| `SPRING_DATASOURCE_PASSWORD` | Password of the database user                                |
| `SERVER_PORT`                | HTTP port of the server, `8080` if not set                   |

## Security

Puffin is meant for test environments, so security findings may be reported openly as GitHub issues.

## License

No license has been chosen yet. Until then, the code may be viewed but not reused.
