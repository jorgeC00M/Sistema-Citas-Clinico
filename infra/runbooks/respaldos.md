# Respaldos

## Preparar (una sola vez)

1. Crear un bucket en un proveedor **distinto** del servidor y del almacenamiento de archivos (P-20).
2. Crear el par de claves en tu PC, **no** en el servidor:

   ```bash
   gpg --quick-gen-key respaldos-citas rsa4096 encrypt never
   gpg --armor --export respaldos-citas > respaldos-publica.asc
   gpg --armor --export-secret-keys respaldos-citas > respaldos-privada.asc
   ```

3. Subir al servidor solo `respaldos-publica.asc`. La privada se guarda como indica `secretos.md`.
4. Completar `.env.postgres`.
5. Programar el respaldo diario (`crontab -e`, 02:00 de Bolivia):

   ```
   0 6 * * * cd /opt/citas && docker compose -f docker-compose.prod.yml exec -T -u postgres postgres respaldar >> /var/log/citas-respaldo.log 2>&1
   ```

El archivado continuo empieza solo: se pierden como máximo 5 minutos.

## Comprobar

```bash
docker compose -f docker-compose.prod.yml exec -u postgres postgres wal-g backup-list
docker compose -f docker-compose.prod.yml exec -u postgres postgres \
  psql -c "select last_archived_time, last_failed_time, last_failed_wal from pg_stat_archiver"
```

Si `last_failed_time` es más reciente que `last_archived_time`, el archivado está fallando. Es urgente: además de no haber respaldo, el disco se llena.

## Restaurar

Siempre en un **volumen nuevo**; nunca encima de la base actual.

1. Copiar la clave privada al servidor, en una carpeta temporal.
2. Con las variables de `.env.postgres` y `WALG_PGP_KEY_PATH` apuntando a la clave **privada**, ejecutar en un contenedor con el volumen nuevo: `restaurar "2026-12-26 14:30:00+00"`.
3. Arrancar PostgreSQL con ese volumen y comprobar los datos.
4. Borrar la clave privada del servidor.

`infra/scripts/probar-respaldo.sh` hace todo ese recorrido con datos de prueba, y corre en cada cambio.
