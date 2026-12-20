-- Isolated Testcontainers-only credentials; not used by Compose or production.
CREATE ROLE marketplace_app LOGIN PASSWORD 'test_application_only' NOSUPERUSER NOCREATEDB NOCREATEROLE;
CREATE ROLE marketplace_migrator LOGIN PASSWORD 'test_migration_only' NOSUPERUSER NOCREATEDB NOCREATEROLE;
GRANT CREATE ON DATABASE marketplace TO marketplace_migrator;
