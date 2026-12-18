# Puffin

Puffin is an end-to-end encrypted chat system: a server, a web client and, later, Android, iOS and desktop clients.

**Puffin is a reference project.** It shows how a product is planned, built, reviewed and released in a traceable way. It runs on test environments only and is not intended for production use.

## Status

Work on MVP-1 (server foundation and accounts) is in progress. The repository contains the project skeleton: server, API specification, admin SPA and web client. Features follow story by story.

## Repository layout

| Directory    | Content                                                                                                                                                               |
| ------------ | --------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `api/`       | OpenAPI specification `openapi.yaml`, the contract between server and clients. Server interfaces and TypeScript clients are generated from it, never written by hand. |
| `server/`    | Spring Boot server (Java 25): REST API under `/api/v1`, Flyway migrations, health endpoint. Its package also contains the admin SPA.                                  |
| `admin-spa/` | Admin user interface (Angular). Built by Maven and served by the server under `/admin/`.                                                                              |
| `webclient/` | Chat web client (Angular). Built separately with npm and released on its own.                                                                                         |
| `docs/`      | Technical documentation: architecture, concepts, configuration, data model and developer guide.                                                                       |

The root `pom.xml` builds `api`, `admin-spa` and `server`. The web client is not part of the Maven build because it is installed and updated separately from the server.

## Build

Set up Java 25, Node.js and Docker as described in [Environment](docs/developer-guide/environment.md), then build and test the API specification, the admin SPA and the server:

```bash
./mvnw verify
```

The result is `server/target/puffin-server-<version>.jar`, with the admin SPA inside.

The web client is built and tested with npm on its own, as described in [Build and test](docs/developer-guide/build.md#web-client). How to skip tests, run the server locally and change the API is described in the [developer guide](docs/developer-guide/).

## Documentation

The technical documentation is in [`docs/`](docs/):

- [Architecture overview](docs/architecture/)
- [Cross-cutting concepts](docs/concepts/)
- [Configuration reference](docs/configuration/)
- [Data model](docs/data-model/)
- [Developer guide](docs/developer-guide/): environment, build and test, conventions, API guideline, CI checks, review and merge

The API is documented by its specification, [`api/openapi.yaml`](api/openapi.yaml).

## Security

Puffin is meant for test environments, so security findings may be reported openly as GitHub issues.

## License

No license has been chosen yet. Until then, the code may be viewed but not reused.
