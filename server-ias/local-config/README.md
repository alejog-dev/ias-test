# Local configuration

Starts only a local PostgreSQL 16 database (no RabbitMQ, Kafka or AWS mocks) for `server-ias`.

## Layout

| Path | Purpose |
|---|---|
| `.env` | Variables for the DBMS (name, user, password, host port) |
| `compose.yaml` | Entry point (`server-ias-local`); includes `postgres/compose.yaml` |
| `postgres/compose.yaml` | `postgres` service, named volume and healthcheck |
| `postgres/init/00.1-transfers.schema.sql` | Creates schema `transfers` (tables `account`, `transfer`), sample data and 25,000 transfers for account `0012345521` |

## Usage

```bash
docker compose -f local-config/compose.yaml up -d
docker compose -f local-config/compose.yaml down
```

| Item | Value |
|---|---|
| Host / port | `localhost:5433` |
| Database | `postgres` |
| Schema | `transfers` |
| User / password | `postgres` / `guest` |

## PostgreSQL notes

- Init scripts run only when the volume is empty. To re-apply them:
  `docker compose -f local-config/compose.yaml down -v` and then `up -d`.
- Verify the tables:
  `docker compose -f local-config/compose.yaml exec postgres psql -U postgres -d postgres -c '\dt transfers.*'`

## Run the service

```bash
./gradlew bootRun --args='--spring.profiles.active=local'
```