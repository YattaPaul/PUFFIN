# Data model

This page gives an overview of what the server stores in its PostgreSQL database and how the schema changes between versions. Each section is written by the change that adds the tables. Until then a section only names what it will cover.

PostgreSQL 16 to 18 is supported (E-64).

## Contents

1. [Overview](#overview)
2. [Accounts](#accounts)
3. [Sessions](#sessions)
4. [Codes and tokens](#codes-and-tokens)
5. [Server settings](#server-settings)
6. [Migrations](#migrations)

## Overview

Will cover: an entity-relationship diagram of all tables, as a Mermaid `erDiagram`, and the conventions for names, keys and timestamps.

The schema has no tables yet.

## Accounts

Will cover: chat accounts and administrator accounts, which are kept separate (E-10). Every user is identified by an internal, unchangeable UUID; the e-mail address is unique and can be changed (E-23).

## Sessions

Will cover: server-side sessions, which are stored in the database (E-34).

## Codes and tokens

Will cover: confirmation codes for registration, the one-time setup code and links for password resets, with their validity and attempt counters.

## Server settings

Will cover: settings that administrators change in the admin UI, such as the mail connection. Mail credentials are stored encrypted (E-24).

## Migrations

The server changes the schema with [Flyway](https://documentation.red-gate.com/flyway) migrations (E-34). When the server starts, Flyway applies every migration that the database does not have yet and records it in the table `flyway_schema_history`. An update of Puffin therefore brings an existing database up to date on its first start.

Migrations are SQL files in [`server/src/main/resources/db/migration/`](../../server/src/main/resources/db/migration/), named `V<version>__<description>.sql`. Flyway also stores a checksum of each applied migration. If a migration is changed after a database got it, the server no longer starts against that database and reports `Migration checksum mismatch for migration version …`. A change to the schema is therefore always a new migration.

| Version | File               | Content                      |
| ------- | ------------------ | ---------------------------- |
| 1       | `V1__baseline.sql` | Baseline. Creates no tables. |
