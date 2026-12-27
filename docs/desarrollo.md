# Levantar el proyecto en tu PC

Necesitas **Docker**, **Java 25** (Temurin) y **Node.js 22** o superior. En Windows, clona el repositorio dentro de WSL2.

## 1. Arrancar

```bash
docker compose -f infra/docker-compose.dev.yml up -d --wait   # PostgreSQL y buzón de correos falso

cd backend                                                     # terminal 1
SPRING_PROFILES_ACTIVE=dev ./mvnw spring-boot:run

cd frontend                                                    # terminal 2
npm ci
npm run dev
```

| Dirección | Qué es |
|---|---|
| http://localhost:3000 | El sistema |
| http://localhost:8025 | Los correos que "envía" (Mailpit) |
| http://localhost:8080/api/docs | Contrato OpenAPI |

## 2. Entrar

Todos usan la contraseña `prueba-local-2027`. Son datos ficticios (`infra/datos-prueba/`).

| Correo | Quién es |
|---|---|
| `pedro@sonrisas.test` | Administrador de Dental Sonrisas |
| `ana@sonrisas.test` | Odontóloga de Dental Sonrisas |
| `carla@sonrisas.test` | Recepción de Dental Sonrisas |
| `luis@sonrisas.test` | Odontólogo en las **dos** clínicas |
| `mario@drlopez.test` | Dueño del Consultorio Dr. López |
| `soporte@prollajta.test` | Superadministrador: ve todas las clínicas y revisa sus pagos |

También puedes crear tu propia clínica en http://localhost:3000/registro. El enlace de confirmación llega a Mailpit.

## 3. Probar

| Qué | Dónde | Comando |
|---|---|---|
| Backend (usa Docker) | `backend/` | `./mvnw verify` |
| Frontend | `frontend/` | `npm run tipos && npm run lint && npm test` |
| Recorridos en el navegador, con el sistema encendido | `e2e/` | `npm ci && npx playwright install chromium && npm test` |
| Respaldos | raíz | `docker build -t citas-postgres infra/docker/postgres && infra/scripts/probar-respaldo.sh citas-postgres` |

## 4. Si cambias la API

El frontend usa un cliente generado. Actualiza el contrato y luego el cliente:

```bash
cd backend && ./mvnw test -Dtest=ContratoApiTest -Dcontrato.actualizar
cd ../frontend && npm run api
```

Todo endpoint nuevo se agrega a la lista de `AislamientoTest`, con su prueba de acceso a datos de otra clínica. Va también en la tabla rol × endpoint de `PermisosTest`. Sin eso, las pruebas fallan.

## 5. Dónde va cada cosa

**Backend**, un paquete por módulo (`00_ARQUITECTURA_DOCKER.md` §3). La raíz del paquete es lo único que otros módulos pueden usar.

```
identidad/
├── web/          controladores: reciben y responden
├── aplicacion/   una clase por acción (IniciarSesion, RenovarSesion…)
├── dominio/      reglas y entidades
└── datos/        consultas
```

**Frontend**: cada pantalla en `app/`, piezas compartidas en `components/`, textos en `textos/es.ts`.

## 6. Empezar de cero

`docker compose -f infra/docker-compose.dev.yml down -v` borra la base local. Los datos de prueba vuelven al arrancar el backend.
