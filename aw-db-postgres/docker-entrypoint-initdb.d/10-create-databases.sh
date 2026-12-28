#!/bin/sh
set -eu

psql --username "$POSTGRES_USER" --dbname "$POSTGRES_DB" \
    --set=backend_password="$USR_BACKEND_PASSWORD" \
    --set=gui_password="$USR_GUI_PASSWORD" \
    --set=auth_password="$USR_AUTH_PASSWORD" \
    --set=liquibase_password="$LIQUIBASE_PASSWORD" \
    --set=ON_ERROR_STOP=1 <<'SQL'
CREATE ROLE usr_backend LOGIN PASSWORD :'backend_password';
CREATE ROLE usr_gui LOGIN PASSWORD :'gui_password';
CREATE ROLE usr_auth LOGIN PASSWORD :'auth_password';
CREATE ROLE liquibase LOGIN PASSWORD :'liquibase_password';

GRANT usr_backend, usr_gui, usr_auth TO liquibase WITH INHERIT FALSE, SET TRUE;

CREATE DATABASE db_backend OWNER usr_backend;
CREATE DATABASE db_gui OWNER usr_gui;
CREATE DATABASE db_auth OWNER usr_auth;

REVOKE ALL PRIVILEGES ON DATABASE postgres FROM PUBLIC;
REVOKE ALL PRIVILEGES ON SCHEMA public FROM PUBLIC;
GRANT CONNECT ON DATABASE postgres TO liquibase;
GRANT USAGE, CREATE ON SCHEMA public TO liquibase;

REVOKE ALL PRIVILEGES ON DATABASE db_backend FROM PUBLIC;
GRANT ALL PRIVILEGES ON DATABASE db_backend TO usr_backend;
GRANT CONNECT ON DATABASE db_backend TO liquibase;
\connect db_backend
REVOKE ALL PRIVILEGES ON SCHEMA public FROM PUBLIC;
GRANT ALL PRIVILEGES ON SCHEMA public TO usr_backend;

REVOKE ALL PRIVILEGES ON DATABASE db_gui FROM PUBLIC;
GRANT ALL PRIVILEGES ON DATABASE db_gui TO usr_gui;
GRANT CONNECT ON DATABASE db_gui TO liquibase;
\connect db_gui
REVOKE ALL PRIVILEGES ON SCHEMA public FROM PUBLIC;
GRANT ALL PRIVILEGES ON SCHEMA public TO usr_gui;

REVOKE ALL PRIVILEGES ON DATABASE db_auth FROM PUBLIC;
GRANT ALL PRIVILEGES ON DATABASE db_auth TO usr_auth;
GRANT CONNECT ON DATABASE db_auth TO liquibase;
\connect db_auth
REVOKE ALL PRIVILEGES ON SCHEMA public FROM PUBLIC;
GRANT ALL PRIVILEGES ON SCHEMA public TO usr_auth;
SQL
