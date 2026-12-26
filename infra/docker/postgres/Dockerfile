# PostgreSQL con WAL-G. Contexto: infra/docker/postgres
FROM golang:1.27 AS walg
# v3.0.11. Se fija el commit y no la etiqueta, que se podría mover. Go comprueba además su hash público.
ARG WALG_COMMIT=7e15f50dcb873471b502669e79e7fde2818ee292
WORKDIR /origen
RUN set -eu; \
    dir=$(go mod download -json "github.com/wal-g/wal-g@${WALG_COMMIT}" | sed -n 's/^\t"Dir": "\(.*\)",$/\1/p'); \
    cp -r "$dir/." . && chmod -R u+w .; \
    CGO_ENABLED=0 go build -trimpath -ldflags "-s -w" -o /wal-g ./main/pg

FROM postgres:18
COPY --from=walg /wal-g /usr/local/bin/wal-g
COPY init/ /docker-entrypoint-initdb.d/
COPY bin/ /usr/local/bin/
# archive_timeout de 5 minutos: es el máximo que se puede perder (RPO, ROB-07).
CMD ["postgres", \
     "-c", "archive_mode=on", \
     "-c", "archive_command=archivar %p", \
     "-c", "archive_timeout=300", \
     "-c", "wal_level=replica"]
