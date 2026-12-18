# Architecture overview

Puffin is a chat system that operators install and run themselves (E-26). Each operator runs one installation. Installations of different operators do not exchange messages, and the architecture must not prevent scaling one installation horizontally later (E-21). Puffin is a reference project and runs on test environments only (E-39).

The diagrams follow the [C4 model](https://c4model.com/): level 1 shows the system in its context, level 2 its building blocks. They are drawn as Mermaid flowcharts, because GitHub renders those reliably. They show the system as planned for the first releases; the table [What is built](#what-is-built) says which parts exist today.

## System context

```mermaid
flowchart TB
    chatUser["Chat user<br/>[Person]<br/><br/>Chats with other users<br/>of the same installation"]
    administrator["Administrator<br/>[Person]<br/><br/>Sets up and manages<br/>the installation"]
    puffin["Puffin<br/>[Software system]<br/><br/>Self-hosted chat system:<br/>server, admin UI and web client"]
    mailServer["Mail server<br/>[External system]<br/><br/>Mail service of the operator,<br/>delivers the mail to users"]

    chatUser -- "Chats, manages own account<br/>[HTTPS]" --> puffin
    administrator -- "Sets up and administers<br/>[HTTPS]" --> puffin
    puffin -- "Sends confirmation codes,<br/>password reset links and notices<br/>[SMTP]" --> mailServer

    classDef person fill:#08427b,stroke:#052e56,color:#ffffff
    classDef system fill:#1168bd,stroke:#0b4884,color:#ffffff
    classDef external fill:#8a8a8a,stroke:#5e5e5e,color:#ffffff
    class chatUser,administrator person
    class puffin system
    class mailServer external
```

- **Chat users** and **administrators** have separate accounts. A chat account cannot be used for administration and the other way round (E-10).
- The **mail server** belongs to the operator, who also owns the sender domain. Puffin needs it for confirmation codes, password resets and notices, so an administrator sets up the connection during the first setup (E-19, E-24).

## Building blocks

```mermaid
flowchart TB
    chatUser["Chat user<br/>[Person]"]
    administrator["Administrator<br/>[Person]"]

    subgraph puffin["Puffin"]
        webClient["Web client<br/>[Container: Angular SPA, served by nginx]<br/><br/>Chat UI, runs in the browser"]
        subgraph serverPackage["Server package"]
            adminSpa["Admin SPA<br/>[Container: Angular SPA]<br/><br/>Admin UI, runs in the browser,<br/>delivered by the server under /admin/"]
            server["Server<br/>[Container: Java 25, Spring Boot 4]<br/><br/>REST API, accounts, sessions, mail"]
        end
        database[("Database<br/>[Container: PostgreSQL 16 to 18]<br/><br/>Accounts, sessions, settings")]
    end

    proxy["Reverse proxy<br/>[Operator infrastructure]<br/><br/>Puts web client and API<br/>under one domain"]
    mailServer["Mail server<br/>[External system]"]

    chatUser -- "Uses<br/>[Browser]" --> webClient
    administrator -- "Uses<br/>[Browser]" --> adminSpa
    webClient -- "Calls the API<br/>[JSON over HTTPS]" --> proxy
    adminSpa -- "Calls the API<br/>[JSON over HTTPS]" --> proxy
    proxy -- "Forwards<br/>[HTTP]" --> server
    server -- "Reads and writes<br/>[JDBC]" --> database
    server -- "Sends mail<br/>[SMTP]" --> mailServer

    classDef person fill:#08427b,stroke:#052e56,color:#ffffff
    classDef container fill:#438dd5,stroke:#2e6295,color:#ffffff
    classDef external fill:#8a8a8a,stroke:#5e5e5e,color:#ffffff
    class chatUser,administrator person
    class webClient,adminSpa,server,database container
    class proxy,mailServer external
```

The reverse proxy also forwards the requests that load the applications: those for the web client to its nginx container, those for the admin SPA to the server.

| Building block    | Responsibility                                                                                                                                                    | Source                                    |
| ----------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------- | ----------------------------------------- |
| Server            | Offers the REST API under `/api/v1` for all clients. Stores accounts, sessions and settings in the database and sends mail.                                       | `server/`                                 |
| Admin SPA         | User interface for administrators. It is part of the server package and never part of the web client, so admin code does not reach chat users (E-31).             | `admin-spa/`                              |
| Web client        | User interface for chat users. It uses only the public API (E-25), runs in its own container and is installed and updated separately from the server (E-30).      | `webclient/`                              |
| API specification | The contract between server and clients. Server interfaces and TypeScript clients are generated from it (E-34, E-35).                                             | `api/`                                    |
| Database          | PostgreSQL. Versions 16 to 18 are supported (E-64). The server brings the schema up to date with Flyway when it starts (E-34).                                    | `server/src/main/resources/db/migration/` |
| Reverse proxy     | Not part of Puffin. The recommended setup puts web client and API under one domain behind a reverse proxy (E-33).                                                 | –                                         |
| Mail server       | Not part of Puffin. Connected over SMTP. Encryption is the default; an unencrypted connection is a visible, restricted exception for a local mail service (E-22). | –                                         |

Clients for Android, iOS and desktop follow in later releases. They use the same API.

## What is built

| Building block | State                                                                                                                                                                                                                                                                                                                                                                                 |
| -------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Server         | Starts against PostgreSQL, applies the database migrations, reports its health under `/actuator/health` and delivers the admin SPA under `/admin/`. The API has one operation, `GET /api/v1/version`, which reports the server version and the API versions it supports. It accepts cross-origin requests to the API only from the web client addresses it is configured with (CORS). |
| Admin SPA      | Empty Angular application. Maven builds it and puts it into the server package.                                                                                                                                                                                                                                                                                                       |
| Web client     | Empty Angular application, built with npm. The build fails if the output contains a fixed server address. Container image with nginx, running without root rights and sending security headers; the server address is set when the container starts. Published images: planned.                                                                                                       |
| Database       | One baseline migration without tables.                                                                                                                                                                                                                                                                                                                                                |
| Mail           | Planned: SMTP settings in the admin UI with a test mail.                                                                                                                                                                                                                                                                                                                              |
| Reverse proxy  | Planned: setup described in the installation guide.                                                                                                                                                                                                                                                                                                                                   |

## Decisions that shape the architecture

Where the table above says something is not built yet, these decisions describe the plan.

- **Server stack (E-34):** Spring Boot 4 on Java 25, built with Maven. PostgreSQL as the database, with Flyway for migrations. Sessions are kept on the server, in the database: a cookie in the browser, a bearer token for apps, separate for chat users and administrators. Passwords are hashed with Argon2id. No JWT.
- **API first (E-34, E-32):** The OpenAPI specification is written first. The API is versioned in its path (`/api/v1`). The server reports its version and the API versions it supports, and clients check them when they start, so that server and web client versions can be combined (E-30).
- **Web stack (E-35):** Admin SPA and web client are two separate Angular applications with their own build and bundle. Both use a TypeScript client generated from the specification with OpenAPI Generator.
- **Separate domains (E-33):** Web client and API under one domain is recommended, but not required. The web client reads the server address at runtime, not at build time, and the server can be told which web client addresses it accepts (CORS). One web client image then fits every operator.
- **One artifact for all environments (AW-11):** Each component is built once. What differs between a test environment and an operator's installation comes from configuration, see the [configuration reference](../configuration/).
