# 01 — Transversal

> **En breve:** lo esencial es el aislamiento entre clínicas (§1), la seguridad (§4), la privacidad (§5) y cuándo una tarea está terminada (§10).

Reglas que aplican a **todos** los módulos. Cualquier desarrollo que no las cumpla no se considera terminado.

Prefijo de requisitos: **TRV**.

---

## 1. Multi-organización (multi-tenant)

- **Organización** = la unidad que contrata el sistema: un consultorio de un solo profesional o una clínica con varios profesionales y sedes.
- Toda tabla de negocio tiene `organizacion_id uuid not null` con índice.
- **TRV-01** Aislamiento en dos capas:
  1. En la aplicación: Spring Security obtiene la organización activa del token y la fija en `ContextoOrganizacion`; los repositorios filtran por ella y ningún endpoint recibe `organizacion_id` desde el cliente para filtrar.
  2. En la base de datos: Row Level Security en cada tabla con la política `organizacion_id = nullif(current_setting('app.organizacion_id', true), '')::uuid`. Si la variable no está definida, la consulta no devuelve filas (denegación por defecto).
  3. **Toda** consulta de negocio corre dentro de una transacción de Spring (`@Transactional`). El gestor de transacciones fija la variable al iniciarla con `set_config(..., true)` (equivale a `SET LOCAL`). Una regla de ArchUnit impide usar el `DataSource` directamente. Las tablas tienen `FORCE ROW LEVEL SECURITY`. El usuario de BD de la aplicación no es dueño de las tablas ni tiene `BYPASSRLS`. Detalle y pruebas de concurrencia en `14_ROBUSTEZ_Y_OPERACION` ROB-03.
- **TRV-02** Prueba automática obligatoria: por cada endpoint de lectura y escritura, un test que intenta acceder a datos de otra organización y debe recibir `404`.
- Las tablas globales (planes, especialidades base, feriados nacionales, plantillas del sistema) no llevan `organizacion_id`.

### Tablas con tratamiento especial
- `organizacion` y `usuario` no llevan la política por organización: hacen falta para resolver el slug público y para iniciar sesión. El backend solo expone de ellas los campos necesarios.
- `sesion`, `sesion_token`, `recuperacion_password` y `verificacion_email` pertenecen a un usuario, no a una organización: tampoco llevan la política.
- `membresia` permite además leer las filas del propio usuario (`app.usuario_id`), **solo mientras no hay organización activa**, para elegirla al entrar.
- Los enlaces de cita (`/c/{token}`), los de invitación y los webhooks llegan sin organización: una función de base de datos con permisos mínimos devuelve solo el `organizacion_id`, y el resto se consulta ya con el contexto fijado.
- El superadministrador trabaja en una organización a la vez, con el contexto de esa organización. Para la lista de todas, una función de base de datos devuelve solo datos administrativos, y solo si quien pregunta es superadministrador.
- `mensaje_sin_asignar` guarda, cifrados y por 24 h como máximo, los mensajes de WhatsApp cuya clínica todavía no se conoce (NOT-06). No tiene `organizacion_id`, ninguna organización puede leerla y solo la usa el proceso que recibe los mensajes.

### Contexto fuera de una petición
El contexto **no** se hereda en tareas programadas, eventos ni otros hilos. Los eventos y las tareas llevan el `organizacionId` en sus datos y lo fijan antes de abrir la transacción. Toda clave de caché incluye el `organizacionId`.

## 2. Identificadores, fechas y dinero

| Tema | Regla |
|---|---|
| IDs | UUID v7 (ordenables por tiempo). Nunca exponer IDs secuenciales. |
| Códigos legibles | Citas: `C-2026-000123` por organización (para hablar por teléfono). Recibos: `R-2026-000045`. |
| Fechas | Guardar en `timestamptz` (UTC). Mostrar y calcular disponibilidad en la zona horaria de la **sede** (por defecto `America/La_Paz`, UTC−4, sin horario de verano). |
| Rangos de cita | Columna `rango tstzrange` `[inicio, fin)` además de `inicio` y `fin`, para la restricción anti-solapamiento. |
| Fechas solo-día | `date` (cumpleaños, feriados). |
| Dinero | Entero en **centavos** (`monto_centavos integer`) + `moneda char(3)` (por defecto `BOB`). Nunca `float`. |
| Teléfonos | Formato E.164 (`+59171234567`). Validar con libphonenumber; país por defecto BO. |
| Documento de identidad | `tipo_documento` (CI, pasaporte, otro) + `numero` + `complemento` + `expedido` (para CI boliviano). |
| Textos de búsqueda | `citext` + `unaccent` para buscar "Perez" y encontrar "Pérez". |

## 3. Convenciones de API

- REST bajo `/api/v1`. JSON en `camelCase`. Nombres de recursos en español y plural: `/citas`, `/pacientes`, `/profesionales`.
- Paginación por cursor: `?limite=20&cursor=...` → `{ datos: [...], siguienteCursor }`.
- Filtros por query: `/citas?desde=2026-12-01&hasta=2026-12-07&profesionalId=...&estado=CONFIRMADA`.
- **TRV-03** Formato de error único:

```json
{ "error": { "codigo": "HORARIO_NO_DISPONIBLE", "mensaje": "El horario ya fue reservado.", "detalles": {} , "requestId": "..." } }
```

| HTTP | Uso |
|---|---|
| 400 | Validación (con `detalles` por campo) |
| 401 | Sin sesión / token vencido |
| 403 | Sin permiso |
| 404 | No existe **o** pertenece a otra organización |
| 409 | Conflicto de negocio (horario tomado, estado inválido) |
| 422 | Regla de negocio no cumplida (fuera de anticipación permitida, etc.) |
| 429 | Límite de peticiones |

- **TRV-04** Idempotencia: `POST /citas`, `POST /reserva-publica/...` y todo lo de pagos aceptan la cabecera `Idempotency-Key`; se guarda 24 h con la respuesta en la tabla `idempotencia` de PostgreSQL. Evita citas duplicadas por doble clic o mala conexión.
- **TRV-05** Concurrencia optimista: las entidades editables tienen `version integer`; `PATCH` exige `If-Match`/`version` y devuelve 409 si cambió.
- Documentación OpenAPI generada automáticamente en `/api/docs` (solo en desarrollo y staging).

## 4. Seguridad

- **TRV-06** HTTPS obligatorio, HSTS, cabeceras de seguridad con Spring Security, CORS limitado a `APP_URL`.
- **TRV-07** Contraseñas con Argon2id. Mínimo 10 caracteres; se verifica contra una lista de contraseñas filtradas comunes.
- **TRV-08** Límites de peticiones (Bucket4j en memoria; los de OTP y bloqueo de cuenta se guardan en PostgreSQL para que un reinicio no los borre):
  - Login: 5 intentos por 15 min por cuenta e IP → bloqueo temporal.
  - Reserva pública: 10 reservas por hora por teléfono; 30 por hora por IP.
  - OTP: 3 envíos por hora por teléfono.
- **TRV-09** Cifrado a nivel de campo (AES-256-GCM) para: notas clínicas, antecedentes, diagnósticos, adjuntos clínicos (el API los cifra antes de subirlos). Los datos de agenda (nombre, teléfono, horario) no se cifran a nivel de campo para poder buscar. Las claves forman un **llavero versionado** (`DATA_ENCRYPTION_KEYS`): cada valor cifrado guarda el identificador de la clave usada (`k2:…`), lo que permite rotarlas sin perder datos (ROB-04, ROB-05). Las claves tienen una copia fuera del servidor (ROB-06).
- **TRV-10** Archivos: bucket privado; los adjuntos administrativos se descargan con una URL firmada de 5 minutos; los **clínicos** los descifra y entrega el API tras verificar permisos, porque se guardan cifrados. Tipos permitidos: jpg, png, webp, pdf; máximo 10 MB.
- Protección contra OWASP Top 10: consultas parametrizadas (JPA y `JdbcClient`), escape en el front (React), validación con Bean Validation en cada entrada, tokens CSRF no necesarios si el refresh token va en cookie `SameSite=Strict` y el access token en memoria.
- Dependencias de Maven y npm revisadas con Trivy y Dependabot.

## 5. Privacidad y datos de salud

Bolivia no tiene aún una ley general de protección de datos (hay anteproyecto de AGETIC, 2024). La historia clínica es confidencial por la Ley 3131 y la norma técnica del expediente clínico. El sistema se diseña con estándares altos desde el inicio:

- **TRV-11** Consentimiento: al reservar, el paciente acepta la política de privacidad (se guarda versión, fecha, IP). Consentimiento **separado** y opcional para mensajes de promoción/recordatorios de control.
- **TRV-12** Derechos del paciente: exportar sus datos (PDF/JSON) y solicitar corrección. La eliminación de datos clínicos **no** se permite antes del plazo legal de conservación; sí se puede anonimizar al paciente que solo tuvo reservas sin atención.
- **TRV-13** Mínimo privilegio: recepción no ve notas clínicas; un profesional solo ve la ficha clínica de pacientes que atendió o que le fueron compartidos (ver `03_USUARIOS_PERMISOS`).
- **TRV-14** Mensajes de WhatsApp y email **nunca** incluyen diagnóstico, motivo clínico detallado ni resultados; solo fecha, hora, profesional y lugar.
- Conservación: historia clínica mínimo 10 años después de la última atención (pendiente confirmar plazo exacto, ver `12_DECISIONES_Y_PENDIENTES`).
- Roles legales: cada organización es **responsable** de los datos de sus pacientes y la plataforma es **encargada**; se formaliza en el contrato de encargo de tratamiento que acepta al registrarse (ROB-30). La política de privacidad informa el país de los servidores y los subencargados (ROB-31).

## 6. Auditoría

- **TRV-15** Tabla `auditoria` (solo inserción, sin UPDATE/DELETE por permisos de BD):
  `id, organizacion_id, usuario_id, accion, entidad, entidad_id, cambios jsonb (antes/después, sin campos cifrados), ip, user_agent, creado_en`.
- Se audita: creación/modificación/cancelación de citas, todo acceso de **lectura** a ficha clínica, cambios de permisos, cambios de precios, movimientos de caja, exportaciones, inicios de sesión.
- Visible para el administrador de la organización (filtros por usuario, fecha, entidad). Retención mínima 5 años.
- Cada registro se encadena con el hash del anterior y se copia a diario a almacenamiento de solo escritura, para detectar cualquier alteración (ROB-22).

## 6 bis. Eventos de dominio

- Todo cambio que otros módulos deben conocer (cita creada, cancelada, pago confirmado, etc.) genera un evento en el registro de Spring Modulith (tabla `event_publication`) **en la misma transacción** que el cambio (ROB-01). Está prohibido llamar a WhatsApp, email o la pasarela directamente dentro de la transacción.
- Todo consumidor de eventos es idempotente (ROB-02): procesar dos veces el mismo evento no tiene efecto adicional.
- Los eventos pueden llegar tarde o en otro orden. Por eso todo consumidor **vuelve a leer el estado actual** antes de actuar y no confía en lo que decía el evento (ROB-02).

## 6 ter. Reglas para todo lo que cambia de estado

Se aplican a citas, pagos, mensajes, suscripciones y cualquier estado nuevo (D-38):

1. **Toda espera tiene plazo y salida.** Ningún estado intermedio puede durar para siempre.
2. **Lo que el sistema cierra solo, una persona puede corregirlo**, con motivo y auditoría, durante un plazo definido.
3. **Cada dato tiene un solo dueño.** Los demás módulos guardan, como mucho, una copia que se actualiza por eventos.
4. **Antes de actuar se comprueba el estado actual.** Todo cambio de estado bloquea la fila (`SELECT … FOR UPDATE`) y vuelve a validar el estado de origen.

## 7. Borrado

- Borrado lógico (`eliminado_en timestamptz null`) en entidades de negocio. Las consultas por defecto excluyen eliminados.
- Las citas **no se eliminan**: se cancelan (queda el historial). La única excepción son las retenciones `EXPIRADA`, que se borran a los 7 días porque nunca llegaron a ser una cita.

## 8. Idioma, formato y experiencia

- Interfaz en español (es-BO). Textos en archivos de traducción para poder agregar otros idiomas.
- Formato de fecha `dd/mm/aaaa`, hora en 24 h por defecto (configurable a 12 h), moneda `Bs 150,00`.
- **TRV-16** Diseño *mobile-first*: todas las pantallas de paciente y la agenda del profesional deben funcionar en un celular de 360 px de ancho.
- **TRV-17** Accesibilidad WCAG 2.1 AA en páginas públicas: contraste, navegación con teclado, etiquetas en formularios, tamaños táctiles ≥ 44 px.
- Estados vacíos con instrucción clara ("Aún no tienes servicios. Crea el primero para que tus pacientes puedan reservar").
- Mensajes de error en lenguaje simple, sin códigos técnicos para el usuario final.

## 9. Funciones por plan (feature flags)

- Tabla `plan_funcion` (ver `02_PLATAFORMA`). El API valida con el decorador `@RequiereFuncion('PAGOS_QR')`; el front oculta o muestra "Disponible en plan Clínica".
- Flags globales para activar funciones en producción de forma gradual (ej. bot de WhatsApp solo para organizaciones piloto).

## 10. Calidad: definición de terminado

Una historia de usuario está **terminada** cuando:
1. Cumple sus criterios de aceptación.
2. Tiene pruebas unitarias de la lógica de negocio y pruebas de API de los endpoints (incluida la prueba de aislamiento TRV-02).
3. Valida entradas en el backend con Bean Validation (la validación del front es solo una ayuda al usuario) y devuelve errores con el formato TRV-03.
4. Registra auditoría si aplica (TRV-15).
5. Funciona en celular (TRV-16).
6. Pasó revisión de código y el pipeline de CI.
7. Está desplegada en staging y probada manualmente.
8. Si cambia la base de datos, la migración es compatible con la versión anterior del código (*expand/contract*, ROB-10) y tiene plan de reversa documentado.
9. Si genera efectos en otros módulos, lo hace por eventos registrados con consumidores idempotentes (§6 bis).
10. Si agrega una dependencia externa (proveedor o API), tiene *circuit breaker*, alternativa y prueba de contrato (ROB-21, ROB-37).
11. Si agrega una métrica de negocio crítica, tiene su alerta (ROB-16).

Los casos de prueba, el flujo manual y las condiciones para publicar están en `15_PRUEBAS_Y_CALIDAD`.

Cobertura de pruebas mínima: 80 % en los módulos `agenda` y `pagos`; 60 % en el resto.
