# Puffin technical documentation

This folder describes how Puffin is built: its architecture, the concepts that cut across its parts, its configuration, its data model and how to work on the code. It describes the current state of the code in the same commit. The API is documented by its specification, [`api/openapi.yaml`](../api/openapi.yaml).

| Area                                      | Content                                                                                          |
| ----------------------------------------- | ------------------------------------------------------------------------------------------------ |
| [Architecture overview](architecture/)    | System context and building blocks, as C4 diagrams                                               |
| [Cross-cutting concepts](concepts/)       | Topics that span several parts, such as sessions, mail delivery and database migrations          |
| [Configuration reference](configuration/) | Every setting an operator can change, with default, effect and the version that added it         |
| [Data model](data-model/)                 | Database tables and migrations                                                                   |
| [Developer guide](developer-guide/)       | Setting up an environment, building and testing, conventions for code, commits and pull requests |

## How this documentation is kept

- It is written in English only. A translation may follow later if it is needed (E-51).
- It changes in the same pull request as the code it describes. A pull request that changes the architecture, a concept, the configuration or the data model also changes the matching page here (E-49).
- A story that adds a setting or something an operator has to know documents it here right away, not at the end of a release (E-52).
- A page says when something is planned but not built yet.

## References to decisions

Puffin is planned in a private space. Decisions there have IDs such as E-31, working rules IDs such as AW-4. These pages mention the ID for traceability, but always state the content of the decision in the text, so they can be understood without access to the planning space. Example: the admin SPA is shipped inside the server package, never as part of the web client (E-31).

The planning space describes why something was decided; this folder describes how it is built. Decisions are not copied here as architecture decision records.
