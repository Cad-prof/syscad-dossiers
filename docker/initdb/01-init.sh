#!/bin/bash
set -euo pipefail

psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname "$POSTGRES_DB" \
  -v owner_pwd="$DOSSIERS_OWNER_PASSWORD" -v app_pwd="$DOSSIERS_APP_PASSWORD" <<'EOSQL'
CREATE ROLE dossiers_owner LOGIN PASSWORD :'owner_pwd';
CREATE ROLE dossiers_app   LOGIN PASSWORD :'app_pwd';

CREATE SCHEMA dossier AUTHORIZATION dossiers_owner;
CREATE SCHEMA journal AUTHORIZATION dossiers_owner;

GRANT CONNECT ON DATABASE syscad_dossiers TO dossiers_owner, dossiers_app;
GRANT USAGE ON SCHEMA dossier, journal TO dossiers_app;

ALTER DEFAULT PRIVILEGES FOR ROLE dossiers_owner IN SCHEMA dossier
  GRANT SELECT, INSERT, UPDATE ON TABLES TO dossiers_app;
ALTER DEFAULT PRIVILEGES FOR ROLE dossiers_owner IN SCHEMA journal
  GRANT SELECT, INSERT ON TABLES TO dossiers_app;
ALTER DEFAULT PRIVILEGES FOR ROLE dossiers_owner
  GRANT USAGE, SELECT ON SEQUENCES TO dossiers_app;

ALTER ROLE dossiers_owner SET search_path = dossier, journal;
ALTER ROLE dossiers_app   SET search_path = dossier, journal;
EOSQL