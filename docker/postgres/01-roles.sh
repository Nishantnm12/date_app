#!/bin/sh
set -eu
# Executed only when the isolated local PostgreSQL volume is initialized.
psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname "$POSTGRES_DB" \
  --set=app_password="$DB_APP_PASSWORD" --set=migration_password="$DB_MIGRATION_PASSWORD" <<'SQL'
CREATE ROLE marketplace_app LOGIN PASSWORD :'app_password' NOSUPERUSER NOCREATEDB NOCREATEROLE;
CREATE ROLE marketplace_migrator LOGIN PASSWORD :'migration_password' NOSUPERUSER NOCREATEDB NOCREATEROLE;
GRANT CREATE ON DATABASE marketplace TO marketplace_migrator;
SQL
