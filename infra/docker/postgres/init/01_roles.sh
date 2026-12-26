#!/bin/bash
# Se ejecuta una sola vez, al crear la base. Usa el superusuario de PostgreSQL.
# - citas_migracion: dueño de las tablas. Solo lo usa Flyway.
# - citas_app:       el que usa el sistema. No es dueño de nada ni puede saltarse RLS.
# - citas_sistema:   sin acceso directo. Es dueño de las pocas funciones que recorren todas las clínicas.
set -euo pipefail
: "${MIGRACION_PASSWORD:?falta MIGRACION_PASSWORD}" "${APP_PASSWORD:?falta APP_PASSWORD}"

psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname "$POSTGRES_DB" \
     -v clave_migracion="$MIGRACION_PASSWORD" -v clave_app="$APP_PASSWORD" -v base="$POSTGRES_DB" <<'SQL'
create role citas_migracion login password :'clave_migracion' nosuperuser nobypassrls nocreatedb nocreaterole;
create role citas_app       login password :'clave_app'       nosuperuser nobypassrls nocreatedb nocreaterole;
create role citas_sistema   nologin bypassrls;
grant citas_sistema to citas_migracion with inherit false, set true;

alter database :"base" owner to citas_migracion;
alter schema public owner to citas_migracion;
revoke all on schema public from public;
revoke all on database :"base" from public;
grant connect on database :"base" to citas_app;
grant usage on schema public to citas_app, citas_sistema;
SQL
