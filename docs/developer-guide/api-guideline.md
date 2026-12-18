# API guideline

Binding rules for the Puffin API: how it is versioned, which changes are compatible and what an incompatible change needs (E-32). They apply to every change of the specification [`api/openapi.yaml`](../../api/openapi.yaml). How to change the specification and the code that implements it is described in [Conventions](conventions.md#changing-the-api).

Server and clients are installed and updated separately, and their versions may be combined, for example an older server with a newer web client (E-30). A client therefore has to be able to rely on the API it was built for, as long as the server supports that API version.

## Versions

- The specification has its own version, `info.version`, in Semantic Versioning (AW-2). Unlike the server and the web client, which are at 0.x, it started at 1.0.0 (E-60). It has not been released yet, so it is still at 1.0.0.
- Its major version is the version in the path: the versions 1.x.y are served under `/api/v1` (E-60). The specification's `servers` entry holds this path; `ApiSpecificationTest` fails if it does not match the major version.
- A compatible change, such as a new operation or a new optional field, raises the minor version (AW-2). A change that leaves the contract as it is, such as a corrected description or example, raises the patch version. An incompatible change raises the major version and leads to a new path, such as `/api/v2` (E-60).
- The versions are to be generated from the commit messages when a component is released (E-41), which is not set up yet. This is why an incompatible change is marked in its commit, see [below](#an-incompatible-change).
- The server reports its own version, the API versions it supports and the version of the specification it implements under `GET /api/v1/version`, without sign-in (E-32). The fields are described in the concept [API contract](../concepts/README.md#api-contract).

## Compatible and incompatible changes

A change is **compatible** if every client that was built against an earlier version with the same major version keeps working, unchanged, with a server of the new version. Any other change is **incompatible**. If a change is not listed below, or you are not sure, treat it as incompatible.

| Change                                                                                                                                                    | Compatible |
| --------------------------------------------------------------------------------------------------------------------------------------------------------- | ---------- |
| A new operation: a new path, or a new method on an existing path                                                                                          | yes        |
| A new optional query parameter, header or field in a request body                                                                                         | yes        |
| A required request parameter or field becomes optional                                                                                                    | yes        |
| A request accepts more than before: a longer maximum length, a wider range, a looser pattern, a new value of an enum that only requests use               | yes        |
| A new field in a response                                                                                                                                 | yes        |
| A new error status for a new kind of error, for example 429 when requests are limited                                                                     | yes        |
| A corrected or added description, summary or example                                                                                                      | yes        |
| An operation, a parameter, a field or an enum value is removed or renamed, or an operation moves to another path                                          | no         |
| A parameter or a field gets another type or format                                                                                                        | no         |
| A new required request parameter or field, or an optional one becomes required                                                                            | no         |
| A request accepts less than before: a shorter maximum length, a narrower range, a stricter pattern                                                        | no         |
| A required field of a response becomes optional or `nullable`, or is no longer sent                                                                       | no         |
| A response can hold more than before: a new value of an enum that responses use, a longer value, a value outside the range that was specified             | no         |
| Another success status or media type, or another status for an error case that already had one                                                            | no         |
| An operation needs a sign-in or a permission that it did not need before                                                                                  | no         |
| An operation, a parameter or a field means something else, or an optional parameter gets another default, even if the specification looks almost the same | no         |

The rules count on clients to:

- ignore fields in a response that they do not know,
- treat an error status that they do not know like any other error of its class, 4xx or 5xx,
- check the server's versions under `GET /api/v1/version` when they start and show a clear notice if the server does not support their API version (E-32). The check in the web client is planned.

## An incompatible change

- It needs a new major version of the specification and a new path, such as `/api/v2` (E-60). The server lists every major version it supports in `apiVersions` of `GET /api/v1/version`.
- Mark the commit, and so the pull request title, as incompatible with `!` after the scope, for example `feat(api)!: …`, or with a `BREAKING CHANGE:` trailer.
- The product owner merges a pull request with an incompatible API change, not the implementation session (E-74).

## How the rules are checked

- **Contract tests** (E-32) make the build fail if the server does not do what the specification says: generated interfaces and guard tests, and the check of every operation's responses against the specification with `ApiContract`. They are described in [Changing the API](conventions.md#changing-the-api) and [CI checks](ci-checks.md#the-checks).
- **Compatibility** of a change is not checked automatically. The review checks every change of the specification against this page.
