# Cross-cutting concepts

This page describes topics that span several building blocks of the [architecture](../architecture/), such as how sessions work or how mail is sent. Each section is written by the change that builds the topic. Until then a section only names what it will cover and the decisions that already frame it. Concrete values such as lengths, limits and durations are not listed before that: the change that builds a topic sets them and documents them here right away (E-52).

## Contents

1. [API contract](#api-contract)
2. [Accounts](#accounts)
3. [Sign-in and sessions](#sign-in-and-sessions)
4. [Passwords](#passwords)
5. [Protection against guessing](#protection-against-guessing)
6. [First setup](#first-setup)
7. [Registration](#registration)
8. [Mail delivery](#mail-delivery)
9. [Configuration](#configuration)
10. [Database migrations](#database-migrations)
11. [Logging and errors](#logging-and-errors)
12. [End-to-end encryption](#end-to-end-encryption)

## API contract

Will cover: how the API is specified, versioned and kept compatible with older clients.

Already decided: the API is versioned in its path (`/api/v1`), the server reports its version and the API versions it supports, and clients check them when they start (E-32). The specification uses OpenAPI 3.0.3 (E-63). Optional fields without a value are left out of responses, with exceptions for empty lists and maps and for `nullable` fields (E-66, E-68).

How to change the API today is described in the developer guide, under [Changing the API](../developer-guide/conventions.md#changing-the-api).

## Accounts

Will cover: the kinds of accounts, how they are created and how users are identified.

Already decided: chat accounts and administrator accounts are separate (E-10). Every user has an internal, unchangeable UUID; the e-mail address is unique, can be changed and is used to sign in (E-23). Administrators get a permission system with the roles Viewer and Admin (E-11). The roles come with MVP-6, a later release; until then there is only the role Admin (E-29).

## Sign-in and sessions

Will cover: how users sign in, how sessions are stored, how long they last and when they end.

Already decided: users sign in with e-mail address and password (E-14). Sessions are kept on the server, in the database, with a cookie in the browser and a bearer token for apps, separately for chat users and administrators; there are no JWTs (E-34). A user who changes their own password ends all their other sessions (E-44). Sessions of administrators end after a time without activity and after a maximum duration; sessions of chat users end after a longer time without use (E-46).

## Passwords

Will cover: password rules, how passwords are stored and how they are reset.

Already decided: passwords are hashed with Argon2id (E-34). One password rule applies to all accounts: a minimum and a maximum length, no rules about which kinds of characters to use, and a check against a list of common passwords (E-46). An administrator gets a notice by mail when their password has been changed (E-46).

Chat users can reset a forgotten password themselves with a link sent by mail (E-16). An administrator can reset the password of a user, who then gets a mail with a link to set a new one (E-13); this comes with MVP-6, a later release (E-29). A reset never changes the access to encrypted history, which only the recovery key controls (E-13, E-16).

## Protection against guessing

Will cover: how repeated failed attempts at sign-in, setup code and password reset are slowed down.

Already decided: there is protection against brute-force attacks for the sign-in of chat users and administrators, for the setup code and for password reset requests (E-43). After several failed attempts within a time window, further attempts are delayed more and more, up to a maximum delay, and the number of attempts per IP address is limited. An account is never locked permanently, because such a lock would itself be a way to attack (E-46). The confirmation code of a registration has its own limit of attempts (E-18).

## First setup

Will cover: how a fresh installation gets its first administrator and its mail settings.

Already decided: the first administrator is created on a welcome screen after the server's first start (E-12). The screen is protected by a one-time setup code that the server writes to its log, and it is disabled after the setup (E-15). Setting up mail with a successful test mail is a required step of the setup; until then nobody can register (E-24).

## Registration

Will cover: how chat users register and confirm their e-mail address.

Already decided: a confirmation code is sent to the given address and must be entered (E-17). The code is numeric, valid for a limited time and allows a limited number of attempts, and a new code can be sent only after a waiting time. The account stays inactive until it is confirmed, and registrations that are not confirmed in time are deleted, so that nobody can block someone else's address for good (E-18).

Registering with an address that is already registered gives the same answer as registering a new one, and the owner of the address gets a notice by mail (E-46). Registration is open only after a test mail has succeeded: in the first setup (E-24) and again after every change of the mail settings (E-46).

## Mail delivery

Will cover: how the server connects to the operator's mail server and reports failures.

Already decided: the mail server and sender domain belong to the operator, and an administrator sets up the connection in the admin UI (E-19). The connection is encrypted with SSL/TLS or STARTTLS by default. With STARTTLS, encryption is mandatory: if the mail server does not offer it, sending stops instead of going on unencrypted. An unencrypted connection is a visible, restricted exception for a local mail service, credentials are never sent in plain text, and there is no option to trust all certificates (E-22). A test mail names the cause of a failure: connection, TLS, sign-in or rejected sender (E-22). The mail credentials are stored encrypted (E-24).

## Configuration

Will cover: where settings come from and how they differ between environments.

Already decided: each component is built once and the same artifact runs in every environment; differences come from configuration only (AW-11). The settings themselves are listed in the [configuration reference](../configuration/).

## Database migrations

Will cover: how the schema changes between versions and how an update brings an existing database up to date.

Already decided: migrations are written for Flyway (E-34), and updates include them, because operators update their own installations (E-26). The existing migrations are listed in the [data model](../data-model/#migrations).

## Logging and errors

Will cover: what the server logs, how errors reach clients and what is never written to a log or an error message.

## End-to-end encryption

Will cover: how messages are encrypted, how keys are stored and backed up. Planned for a later release.

Already decided: the server stores and distributes message content as an opaque block and never reads it, already before encryption is built (E-28). Keys can be backed up encrypted on the server and restored with a recovery key; without the recovery key, the history cannot be restored (E-07).
