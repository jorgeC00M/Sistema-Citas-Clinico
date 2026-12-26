#!/bin/bash
# Comprueba que un respaldo de WAL-G sirve: respalda, simula un borrado por error y vuelve al minuto anterior.
# Uso: infra/scripts/probar-respaldo.sh <imagen de postgres>
# Trabaja solo con contenedores, volúmenes y claves temporales que crea él mismo.
set -euo pipefail
imagen="${1:?falta la imagen}"
id="prueba-respaldo-$$"
limpiar() {
  docker stop "$id-a" "$id-b" >/dev/null 2>&1 || true
  docker volume rm "$id-respaldos" "$id-datos" "$id-claves" >/dev/null 2>&1 || true
}
trap limpiar EXIT

echo "1. Claves de cifrado de prueba"
docker volume create "$id-claves" >/dev/null
docker volume create "$id-respaldos" >/dev/null
docker volume create "$id-datos" >/dev/null
docker run --rm --entrypoint bash -v "$id-claves:/claves" -v "$id-respaldos:/respaldos" "$imagen" -c '
  export GNUPGHOME=$(mktemp -d); cd /claves
  gpg --batch --quiet --passphrase "" --quick-gen-key prueba rsa3072 encrypt never 2>/dev/null
  gpg --batch --armor --export prueba > publica.asc
  gpg --batch --armor --export-secret-keys prueba > privada.asc
  chown -R postgres:postgres /claves /respaldos'

base=(-v "$id-respaldos:/respaldos" -v "$id-claves:/claves:ro" -e WALG_FILE_PREFIX=/respaldos -e WALG_DELTA_MAX_STEPS=6
      -e WALG_COMPRESSION_METHOD=zstd -e POSTGRES_PASSWORD=x -e POSTGRES_DB=citas -e MIGRACION_PASSWORD=x -e APP_PASSWORD=x)
sql() { docker exec -i "$1" psql -U postgres -d citas -qtA -v ON_ERROR_STOP=1 -c "$2"; }
esperar() { for _ in $(seq 60); do docker exec "$1" pg_isready -q -h 127.0.0.1 -U postgres 2>/dev/null && return; sleep 1; done; docker logs "$1" | tail -30; exit 1; }

echo "2. Base con datos. El servidor tiene solo la clave pública: no puede leer sus propios respaldos"
docker run -d --rm --name "$id-a" "${base[@]}" -e WALG_PGP_KEY_PATH=/claves/publica.asc "$imagen" >/dev/null
esperar "$id-a"
sql "$id-a" "create table cita_prueba (id int primary key, nota text); insert into cita_prueba values (1, 'primera')"
docker exec -u postgres "$id-a" respaldar | tail -1
sql "$id-a" "insert into cita_prueba values (2, 'después del respaldo completo')"
docker exec -u postgres "$id-a" respaldar | tail -1
sql "$id-a" "insert into cita_prueba values (3, 'solo está en el WAL')"
sleep 1
momento=$(sql "$id-a" "select now()")
sleep 1
sql "$id-a" "delete from cita_prueba"
sql "$id-a" "select pg_switch_wal()" >/dev/null
for _ in $(seq 30); do
  [ "$(sql "$id-a" "select last_archived_wal >= pg_walfile_name(pg_current_wal_lsn() - 16777216) from pg_stat_archiver")" = t ] && break
  sleep 1
done
docker stop "$id-a" >/dev/null

echo "3. Todos los archivos de datos están cifrados"
docker run --rm --entrypoint bash -v "$id-respaldos:/respaldos:ro" "$imagen" -c '
  export GNUPGHOME=$(mktemp -d); total=0
  while read -r archivo; do
    gpg --batch --list-packets "$archivo" 2>&1 | grep -q "^:pubkey enc packet" || { echo "FALLA: sin cifrar $archivo" >&2; exit 1; }
    total=$((total + 1))
  done < <(find /respaldos -name "*.zst")
  [ "$total" -ge 5 ] || { echo "FALLA: solo hay $total archivos" >&2; exit 1; }
  echo "   $total archivos revisados"'

echo "4. Restaurar en otra base, al minuto anterior al borrado ($momento)"
privada=("${base[@]}" -v "$id-datos:/var/lib/postgresql" -e WALG_PGP_KEY_PATH=/claves/privada.asc)
docker run --rm --entrypoint bash "${privada[@]}" "$imagen" -c 'mkdir -p "$PGDATA" && chown -R postgres:postgres /var/lib/postgresql'
docker run --rm -u postgres --entrypoint restaurar "${privada[@]}" "$imagen" "$momento"
docker run -d --rm --name "$id-b" "${privada[@]}" "$imagen" postgres >/dev/null
esperar "$id-b"
for _ in $(seq 30); do [ "$(sql "$id-b" "select pg_is_in_recovery()")" = f ] && break; sleep 1; done
filas=$(sql "$id-b" "select string_agg(id::text, ',' order by id) from cita_prueba")
[ "$filas" = "1,2,3" ] || { echo "FALLA: se esperaban las filas 1,2,3 y hay: $filas" >&2; exit 1; }
echo "Correcto: volvieron las 3 filas, incluida la que solo estaba en el WAL"
