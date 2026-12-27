# 00 — Arquitectura y Docker

> **En breve:** tres contenedores (Spring Boot, Next.js y PostgreSQL) en un solo servidor. Lee §2 para las tecnologías, §3 para los módulos, §5 para el servidor y §8 para los respaldos.

> Sistema de reservas de citas para profesionales de la salud (médicos, odontólogos, psicólogos, nutricionistas, fisioterapeutas, etc.).
> Nombre provisional: **ProLlajta Citas**. Mercado inicial: Bolivia (Cochabamba), con posibilidad de ampliar a Latinoamérica.
> Stack vigente desde el 21/12/2026: **Java + Spring Boot, React con Next.js y PostgreSQL** (decisiones D-24 a D-37 en `12_DECISIONES_Y_PENDIENTES`).

---

## 1. Visión de la arquitectura

Es un **sistema web**, instalable como PWA. No hay programa de escritorio ni app nativa. Funciona como **SaaS multi-organización** (multi-tenant): una sola instalación y una sola base de datos atienden a todos los clientes, y los datos de cada uno quedan aislados.

```
                  Internet (HTTPS)
                        │
              ┌─────────▼─────────┐
              │   Proxy inverso   │  el que ya exista en el VPS, o Caddy
              └───┬───────────┬───┘
         /api/*   │           │   /*
        ┌─────────▼───┐   ┌───▼──────────┐
        │     api     │◄──┤     web      │  Next.js (React): solo interfaz
        │ Spring Boot │   │ SSR público  │
        │             │   │ + panel      │
        │ API REST    │   └──────────────┘
        │ + eventos   │
        │ + tareas    │──────► Almacenamiento S3 externo (fotos, adjuntos)
        └──────┬──────┘──────► WhatsApp Cloud API · SMTP · Pasarela QR
               │
        ┌──────▼──────┐
        │ PostgreSQL  │──────► Respaldos continuos en otro proveedor
        │ datos,      │
        │ eventos,    │
        │ tareas      │
        └─────────────┘
```

**Principios**
1. **Monolito modular**: un solo backend dividido en módulos con límites verificados por Spring Modulith.
2. **Una sola base PostgreSQL compartida**, con `organizacion_id` en cada tabla de negocio y Row Level Security (RLS) como segunda barrera (ver `01_TRANSVERSAL`).
3. **Toda la lógica vive en Spring Boot.** Next.js no accede a la base de datos ni contiene reglas de negocio.
4. **Trabajo en segundo plano dentro del mismo proceso `api`**: lo que depende de terceros o del tiempo (WhatsApp, recordatorios, liberar horarios) se ejecuta como tarea de db-scheduler, nunca dentro de la petición HTTP.
5. **Ningún evento se pierde**: se guardan en PostgreSQL en la misma transacción que el cambio (ROB-01).
6. **Ningún fallo externo detiene la reserva**: WhatsApp, email y la pasarela tienen *circuit breaker* y alternativa (ROB-37).
7. **Empezar ligero**: tres contenedores. Cada servicio adicional se agrega solo cuando una medición lo justifique (§5).

---

## 2. Stack tecnológico

| Capa | Tecnología | Motivo |
|---|---|---|
| Lenguaje backend | **Java 25 LTS** (Eclipse Temurin) | LTS vigente; distribución gratuita que se puede entregar a clientes |
| Backend | **Spring Boot 4** (4.1 como mínimo; usar la menor estable más reciente al iniciar M0) | Cada menor tiene unos 13 meses de soporte gratuito; el de 4.0 termina el 31/12/2026 |
| Módulos y eventos | **Spring Modulith 2** (versión compatible con la de Spring Boot) | Límites entre módulos verificables y registro persistente de eventos |
| Acceso a datos | **Spring Data JPA** para lo habitual; **SQL con `JdbcClient`** para el motor de disponibilidad y los reportes | Control total donde importa el rendimiento |
| Migraciones | **Flyway** (SQL) | Permite `EXCLUDE USING gist` y RLS directamente |
| Base de datos | **PostgreSQL 18** (+ `btree_gist`, `pgcrypto`, `citext`, `unaccent`, `pg_trgm`) | Anti doble reserva, aislamiento por fila, búsquedas sin acentos |
| Tareas programadas | **db-scheduler** (`db-scheduler-spring-boot-4-starter`) | Guarda las tareas en PostgreSQL; no requiere Redis |
| Caché y límites | **Caffeine** y **Bucket4j** en memoria | Suficiente con una sola instancia |
| Seguridad | **Spring Security** (JWT + refresh token, Argon2id) | Login propio; compatible con OIDC si luego se agrega Keycloak |
| Tolerancia a fallos | **Resilience4j** | *Circuit breakers* y reintentos |
| Contrato de API | **springdoc-openapi** → cliente TypeScript generado con **orval** | Si cambia la API, el frontend falla al compilar y no en producción |
| Frontend | **React con Next.js 16** (App Router) + TypeScript + Tailwind CSS + shadcn/ui; Node.js 22 LTS o superior | SSR en las páginas públicas: rapidez en el celular y vista previa en WhatsApp |
| Datos y formularios | **TanStack Query**, **React Hook Form** + **Zod** | Estándar para paneles con muchos formularios |
| Calendario | **FullCalendar** | Vistas día, semana y mes; arrastrar y soltar. La vista con columnas por profesional o recurso es de su edición *Premium*, de pago (P-21) |
| Archivos | **Almacenamiento S3 externo** (Cloudflare R2 o similar) | No ocupa memoria ni disco del VPS |
| Proxy | El que ya use el VPS (Nginx, Caddy o Traefik); **Caddy** en un VPS propio | Los puertos 80 y 443 solo admiten uno |
| Email | SMTP (Brevo, SES o similar); Mailpit en desarrollo | |
| WhatsApp | WhatsApp Business Cloud API (Meta) | Recordatorios con botones, OTP |
| Pagos | Pasarela QR boliviana detrás de una interfaz propia (P-03) | |
| Pruebas | **JUnit 5**, **Testcontainers**, **ArchUnit**, **jqwik** (backend); **Vitest** (frontend); **Playwright** (E2E); **k6** (carga) | PostgreSQL real en las pruebas |
| CI/CD | GitHub Actions → registro de imágenes → despliegue por SSH | **Nunca se compila en el VPS** |

**Reglas de JPA**
- `spring.jpa.open-in-view=false`.
- Sin caché de segundo nivel de Hibernate: podría mezclar datos de dos clientes.
- Las consultas de listas usan proyecciones o *fetch join*, para evitar el problema N+1.

---

## 3. Estructura del repositorio

```
sistema-clinico/
├── backend/                          # Spring Boot (Maven)
│   └── src/
│       ├── main/java/bo/prollajta/citas/
│       │   ├── plataforma/           # organizaciones, planes, suscripciones
│       │   ├── identidad/            # login, tokens, OTP, usuarios, membresías, roles
│       │   ├── profesionales/        # profesionales, servicios, horarios, sedes, recursos
│       │   ├── pacientes/            # pacientes, ficha clínica, adjuntos, odontograma
│       │   ├── agenda/               # disponibilidad, citas, lista de espera
│       │   ├── reservapublica/       # endpoints sin login para pacientes
│       │   ├── notificaciones/       # reglas, plantillas, recordatorios, respuestas
│       │   ├── pagos/                # adelantos QR, caja
│       │   ├── reportes/
│       │   ├── auditoria/
│       │   ├── mensajeria/           # conexión con WhatsApp y email (solo envía)
│       │   ├── pasarela/             # conexión con la pasarela QR
│       │   └── compartido/           # contexto de organización, errores, cifrado, dinero
│       ├── main/resources/db/migration/   # Flyway: V1__..., V2__...
│       └── test/java/
├── frontend/                         # Next.js
│   ├── app/(publico)/                # /r/[slug] reserva, /c/[token] gestionar cita
│   ├── app/(panel)/                  # /panel/... recepción, profesional, administrador
│   ├── app/(plataforma)/             # /admin-plataforma/... superadmin
│   ├── components/ui/                # componentes reutilizables
│   └── lib/api/                      # cliente generado desde OpenAPI (no editar a mano)
├── e2e/                              # Playwright
├── infra/
│   ├── datos-prueba/                 # clínicas y usuarios ficticios
│   ├── docker/                       # Dockerfiles
│   ├── docker-compose.dev.yml
│   ├── docker-compose.prod.yml
│   ├── runbooks/
│   └── scripts/
├── 00_… a 15_….md                   # estos documentos
└── docs/
    ├── desarrollo.md                 # cómo levantar el proyecto
    └── adr/                          # decisiones técnicas
```

**Regla de módulos:** cada paquete expone solo su API pública. Un módulo no lee las tablas de otro: usa su interfaz o escucha sus eventos. `ApplicationModules.verify()` lo comprueba en cada build, y cada módulo se prueba por separado con `@ApplicationModuleTest`.

**Dependencias permitidas.** Cada módulo puede usar solo los de los niveles inferiores que se indican. Nunca hacia arriba, para que no haya ciclos.

| Nivel | Módulo | Puede usar |
|---|---|---|
| 1 | `compartido`, `auditoria`, `mensajeria`, `pasarela` | solo `compartido` |
| 2 | `plataforma` | `mensajeria`, `pasarela` |
| 3 | `profesionales` | `plataforma` |
| 4 | `identidad` | `plataforma`, `profesionales`, `mensajeria` |
| 4 | `pacientes` | `plataforma`, `profesionales` |
| 5 | `pagos` | `plataforma`, `pacientes`, `pasarela` |
| 6 | `agenda` | `plataforma`, `profesionales`, `pacientes`, `pagos` |
| 7 | `notificaciones` | `plataforma`, `identidad`, `profesionales`, `pacientes`, `pagos`, `agenda`, `mensajeria` |
| 7 | `reservapublica` | `plataforma`, `identidad`, `profesionales`, `pacientes`, `pagos`, `agenda` |
| 8 | `reportes` | vistas SQL de solo lectura (`vw_…`) que publica cada módulo |

Todos pueden usar además `compartido` y `auditoria`. Cómo se comunican (llamadas y eventos) está en `15_PRUEBAS_Y_CALIDAD` §2.

---

## 4. Contenedores

| Servicio | Imagen | Puerto interno | Límite de memoria (piloto) | Notas |
|---|---|---|---|---|
| `api` | build `infra/docker/api.Dockerfile` (JRE Temurin 25) | 8080 | 768 MB | API y tareas en segundo plano |
| `web` | build `infra/docker/web.Dockerfile` | 3000 | 256 MB | Next.js en modo `standalone` |
| `postgres` | build propio sobre `postgres:18`, con WAL-G | 5432 (solo red interna) | 512 MB | Volumen `pgdata`; archiva WAL hacia el proveedor externo |
| `caddy` | caddy:2-alpine | 80, 443 | 64 MB | **Solo si el VPS no tiene ya un proxy** |
| `mailpit` | axllent/mailpit | 8025 | — | Solo desarrollo |

En desarrollo, los archivos se guardan en una carpeta local mediante otra implementación de la interfaz `AlmacenArchivos`.

Esquema orientativo de `docker-compose.prod.yml`:

```yaml
services:
  postgres:
    image: registro/prollajta-postgres:${VERSION}
    env_file: .env.postgres
    volumes: [pgdata:/var/lib/postgresql]
    mem_limit: 512m
    healthcheck: { test: ["CMD-SHELL", "pg_isready"], interval: 10s }
  api:
    image: registro/prollajta-api:${VERSION}
    env_file: .env.api
    environment:
      JAVA_TOOL_OPTIONS: "-XX:+UseSerialGC -XX:MaxRAMPercentage=60"
    depends_on: { postgres: { condition: service_healthy } }
    mem_limit: 768m
  web:
    image: registro/prollajta-web:${VERSION}
    env_file: .env.web
    mem_limit: 256m
volumes: { pgdata: {} }
```

Los límites son **valores iniciales estimados**: se ajustan con la prueba de carga (ROB-19).

Las migraciones se ejecutan antes de actualizar `api`, con la misma imagen en un contenedor de un solo uso (perfil `migrar`) y un usuario de base de datos distinto. Deben ser compatibles con la versión anterior del código (*expand/contract*, ROB-10).

---

## 5. Servidores y crecimiento

### Perfil piloto: VPS actual, compartido con otros proyectos
**1 vCPU · 4 GB de RAM · 50 GB NVMe · 4 TB de tráfico**

- Uso: piloto con **1 o 2 clínicas**.
- Requisito: al menos **2 GB de memoria disponible** (columna *available* de `free -h`) con los otros proyectos funcionando.
- Agregar 2 GB de swap.
- El proxy existente dirige el dominio hacia `web` y `api`.
- Red Docker propia; PostgreSQL sin puerto público y sin compartirse con otros proyectos.
- Despliegue de madrugada, con un corte breve (con 1 vCPU, Spring Boot puede tardar cerca de un minuto en arrancar).

### Perfil producción: VPS propio
**2 vCPU · 8 GB de RAM** o más

- **Obligatorio antes del primer cliente que pague.** Separa los datos clínicos de los otros proyectos y da margen de CPU.
- Mudanza: copiar la configuración, restaurar la base y cambiar el DNS. No cambia el código.
- Límites iniciales: `api` 1,5 GB, `postgres` 2 GB, `web` 512 MB.
- Permite el despliegue sin caída (ROB-09).

### Qué se agrega y cuándo

| Componente | Señal para agregarlo |
|---|---|
| **Segunda instancia de `api`** | CPU sostenida > 70 % o necesidad de alta disponibilidad |
| **Valkey** (licencia BSD) | Al existir dos instancias de `api`: caché y límites compartidos |
| **`LISTEN/NOTIFY` de PostgreSQL** | Al existir dos instancias: propagar los avisos de la agenda en tiempo real |
| **PostgreSQL en servidor aparte** | La base necesita más memoria que la disponible |
| **Keycloak** | Un cliente exige entrar con sus propias cuentas (SSO, LDAP) |
| **SeaweedFS** (Apache 2.0) | Un cliente compra el sistema instalado y no puede usar almacenamiento externo |
| **Prometheus y Grafana** | Hay varios servidores que vigilar |

No se usan **MinIO** (su edición comunitaria quedó en mantenimiento y sin binarios) ni **Redis 8** (AGPL, RSAL o SSPL; Valkey es equivalente y permisivo).

---

## 6. Variables de entorno

| Variable | Ejemplo | Uso |
|---|---|---|
| `SPRING_PROFILES_ACTIVE` | prod | Perfil |
| `APP_URL` | https://app.prollajta.bo | Enlaces en mensajes |
| `SPRING_DATASOURCE_URL` / `_USERNAME` / `_PASSWORD` | jdbc:postgresql://postgres:5432/citas | Usuario de la aplicación, **sin** `BYPASSRLS` |
| `FLYWAY_USER` / `FLYWAY_PASSWORD` | | Solo en el contenedor de migraciones |
| `API_URL_INTERNA` | http://api:8080 | Llamadas de Next.js desde el servidor |
| `JWT_ACCESS_SECRET` | (64 bytes aleatorios) | Firma del *access token*. El *refresh token* es aleatorio y no necesita secreto |
| `DATA_ENCRYPTION_KEYS` | `k1:base64…,k2:base64…` | Llavero de claves AES-256 versionadas (ROB-04) |
| `DATA_ENCRYPTION_ACTIVE_KEY` | `k2` | Clave con la que se cifra lo nuevo |
| `S3_ENDPOINT`, `S3_BUCKET`, `S3_ACCESS_KEY`, `S3_SECRET_KEY` | | Archivos |
| `BACKUP_S3_*` | | Respaldos: **otro proveedor y otras credenciales** |
| `SMTP_HOST`, `SMTP_USER`, `SMTP_PASS`, `MAIL_FROM` | | |
| `ALERTAS_EMAIL` | soporte@prollajta.bo | Quién recibe los avisos del superadministrador (pagos por revisar) |
| `INSTRUCCIONES_PAGO` | (texto) | A dónde pagan las clínicas su plan; se muestra tal cual |
| `WA_PHONE_NUMBER_ID`, `WA_ACCESS_TOKEN`, `WA_VERIFY_TOKEN`, `WA_APP_SECRET` | | WhatsApp Cloud API |
| `PAY_PROVIDER`, `PAY_API_KEY`, `PAY_WEBHOOK_SECRET` | `libelula` | Pasarela QR |
| `SENTRY_DSN` | (opcional) | Errores |

Reglas: nunca subir `.env` al repositorio; incluir `.env.example` con valores ficticios. En el servidor, los secretos se guardan cifrados con **sops** (ROB-36). Las claves de cifrado de datos tienen una copia fuera del servidor, separada de los respaldos (ROB-06).

---

## 7. Entornos

| Entorno | Dónde | Datos | Particularidades |
|---|---|---|---|
| Desarrollo | PC del desarrollador | Ficticios | Mailpit; WhatsApp y pagos simulados |
| Staging | VPS temporal por horas, creado para probar | Ficticios | Mismas imágenes que producción. **No** corre en el VPS del piloto: competiría por CPU y memoria |
| Producción | Perfil piloto y luego perfil producción (§5) | Reales | Respaldos, monitoreo, HTTPS |

---

## 8. Respaldos y recuperación

- **WAL-G desde el primer día** (ROB-07): respaldo completo semanal, incremental diario y **archivado continuo de WAL**, cifrado y enviado a un proveedor **distinto** del VPS y del almacenamiento de archivos (por ejemplo, Backblaze B2). Permite restaurar a cualquier minuto de los últimos 30 días. `archive_timeout` de 5 minutos.
- Un `pg_dump` lógico diario (03:00, hora Bolivia) y uno antes de cada migración, para restauraciones parciales.
- **Restaurar un solo cliente**: se restaura el respaldo en una base temporal y se copian solo las filas de su `organizacion_id`. El procedimiento queda escrito y probado (ROB-27).
- Los archivos se copian a diario al segundo proveedor.
- **Prueba de restauración automatizada mensual** (ROB-08), incluida la recuperación de las claves de cifrado.
- Objetivos: **RPO ≤ 5 min** en la base de datos y ≤ 24 h en archivos; **RTO ≤ 4 h** (ROB-11).

Se eligió WAL-G en lugar de pgBackRest porque este último fue archivado en abril de 2026 y hay informes contradictorios sobre su continuidad.

---

## 9. Observabilidad

- Logs en JSON con `request_id`, `organizacion_id` y `usuario_id`; **nunca** datos clínicos ni teléfonos completos. Rotación de logs de Docker, para no llenar el disco.
- **Spring Boot Actuator**: `/actuator/health/liveness` y `/actuator/health/readiness`. Los demás endpoints no se publican en internet.
- Monitoreo externo de disponibilidad cada 1–5 min (servicio externo, no en el mismo VPS).
- Errores en un servicio externo tipo Sentry, sin datos personales.
- Alertas técnicas: API caída, disco > 80 %, memoria > 90 %, uso continuo de swap, tareas fallidas, archivado WAL fallido.
- **Alertas del negocio**: ver ROB-16.
- `pg_stat_statements` activo y revisión de consultas lentas (ROB-25).

---

## 10. Objetivos no funcionales

| Indicador | Meta |
|---|---|
| Disponibilidad mensual | ≥ 99,5 % |
| Carga de la página pública de reservas en 4G | < 2,5 s (LCP) |
| Respuesta de consulta de disponibilidad | < 300 ms (p95) |
| Creación de cita | < 500 ms (p95) |
| Envío de recordatorio | dentro de ±5 min de la hora programada |
| Navegadores | Chrome, Edge, Firefox y Safari, últimas 2 versiones; Android 9+ |

---

## 11. CI/CD

1. **Pull request**: compilación, pruebas unitarias, de módulos (Modulith y ArchUnit), de propiedades (ROB-18) y de API con Testcontainers; lint y tipos del frontend; verificación de que el cliente generado coincide con OpenAPI; compatibilidad de la migración (ROB-10); Trivy (ROB-38). Revisión de código (ROB-35).
2. **Merge a `main`**: GitHub Actions construye las imágenes, las etiqueta con el hash del commit y las publica en el registro.
3. **Tag `vX.Y.Z`**: despliegue a **producción** con aprobación manual:
   - *Perfil piloto*: verificar respaldo → migraciones → descargar imágenes → reiniciar de madrugada → verificar `readiness`. Volver atrás = usar la etiqueta anterior.
   - *Perfil producción*: blue/green (ROB-09).
4. Pruebas E2E, de fallas (ROB-20) y de carga (ROB-19) en staging, antes del piloto y antes del lanzamiento.
5. Pruebas de contrato nocturnas contra WhatsApp y la pasarela (ROB-21), ejecutadas en GitHub Actions.

## 12. Calendario de actualizaciones

| Componente | Frecuencia |
|---|---|
| Parches de seguridad (Spring Boot, Next.js, imágenes base) | Mensual; los críticos, de inmediato |
| Spring Boot, versión menor | Cada 6 meses |
| Next.js, versión mayor | Una vez al año |
| Java LTS y PostgreSQL, versión mayor | Cada 2 años |
