# Configuration reference

This page lists every setting an operator can change, per component. Each component is built once, and the same artifact runs in every environment; what differs between environments comes from configuration only, never from the build (AW-11).

## How settings are passed

The server is a Spring Boot application and reads its settings from environment variables. Spring Boot reads more of its own properties the same way; this page lists only the ones Puffin uses.

Passwords and other secrets are passed as environment variables too. They never go into the repository or a log.

## Server

| Variable                     | Default | Effect                                                                                                | Since |
| ---------------------------- | ------- | ----------------------------------------------------------------------------------------------------- | ----- |
| `SPRING_DATASOURCE_URL`      | none    | JDBC URL of the PostgreSQL database, for example `jdbc:postgresql://localhost:5432/puffin`. Required. | 0.1.0 |
| `SPRING_DATASOURCE_USERNAME` | none    | Database user.                                                                                        | 0.1.0 |
| `SPRING_DATASOURCE_PASSWORD` | none    | Password of the database user.                                                                        | 0.1.0 |
| `SERVER_PORT`                | `8080`  | HTTP port of the server.                                                                              | 0.1.0 |

Without `SPRING_DATASOURCE_URL`, the server does not start and reports: `Failed to configure a DataSource: 'url' attribute is not specified and no embedded datasource could be configured.`

PostgreSQL 16 to 18 is supported (E-64). On startup, the server brings the database schema up to date, see [Database migrations](../data-model/#migrations).

## Web client

The web client has no settings yet. It calls the API under `/api/v1` on its own address. Planned: the server address is set when the web client's container starts, not when it is built, so one image fits every operator (E-33).

## Adding a setting

A change that adds or changes a setting updates this page in the same pull request (E-52). Use one row per variable:

| Column   | Content                                                                                                                       |
| -------- | ----------------------------------------------------------------------------------------------------------------------------- |
| Variable | Name of the environment variable, in code format                                                                              |
| Default  | Value used when the variable is not set, or "none"                                                                            |
| Effect   | What the setting changes, with an example if the format is not obvious. "Required" if the component does not start without it |
| Since    | Version of the component that introduced the variable, for example `0.2.0`                                                    |

Versions are those of the component: the server package and the web client each have their own (AW-2). The server's first release will be 0.1.0; it has not been released yet.
