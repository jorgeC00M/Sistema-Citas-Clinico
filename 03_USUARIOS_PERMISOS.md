# 03 — Usuarios y permisos

Autenticación, roles y qué puede hacer cada uno.

Prefijo de requisitos: **USR**.

---

## En breve

| | |
|---|---|
| **Qué resuelve** | Quién entra y qué puede hacer cada uno |
| **Módulo de código** | `identidad` |
| **Depende de** | Plataforma, Profesionales |
| **En el MVP (M0–M6)** | USR-01 a 05, 08, 09 y 11 a 16 |
| **Después** | Doble factor, lista de sesiones, cuenta de paciente (USR-06, 07, 10) |
| **Lo que no puede fallar** | Recepción y administrador no ven notas clínicas |

---

## 1. Roles

| Rol | Ámbito | Descripción |
|---|---|---|
| `SUPERADMIN` | Plataforma | Equipo ProLlajta (ver `02_PLATAFORMA`). No pertenece a organizaciones. |
| `ADMIN` | Organización | Dueño o administrador de la clínica. Todo dentro de su organización. Puede ser también profesional. |
| `PROFESIONAL` | Organización | Médico, odontólogo, psicólogo… Gestiona su agenda y la ficha clínica de sus pacientes. |
| `RECEPCION` | Organización | Secretaria / asistente. Agenda de los profesionales asignados, pacientes (datos administrativos) y caja. |
| `PACIENTE` | Global (opcional) | Persona que reserva. **No necesita cuenta**: reserva con teléfono + código OTP. La cuenta es opcional para ver su historial. |

Un usuario puede tener **varios roles** y pertenecer a **varias organizaciones** (ej. un médico que atiende en su consultorio y en una clínica). Al iniciar sesión elige la organización activa; puede cambiar sin volver a entrar.

## 2. Modelo de datos

```
usuario
  id, email (citext, único), telefono, nombre, apellido, password_hash,
  email_verificado_en, dos_factores_activo, dos_factores_secreto (cifrado),
  ultimo_acceso_en, bloqueado_hasta, intentos_fallidos, intentos_desde, estado (ACTIVO|INACTIVO),
  superadmin (solo se asigna a mano en la base: infra/runbooks/superadmin.md)

membresia
  id, usuario_id, organizacion_id, roles (enum[]),   -- su perfil: profesional.usuario_id
  estado (ACTIVO|SUSPENDIDO), permisos_version, creado_en      -- quien invitó está en `invitacion`
  único (usuario_id, organizacion_id)

recepcion_profesional         -- qué agendas maneja cada recepcionista
  membresia_id, profesional_id

permiso_extra                 -- ajustes finos por membresía (opcional)
  membresia_id, permiso, concedido (bool)

sesion                        -- un dispositivo
  id, usuario_id, organizacion_activa_id, ip, user_agent, creado_en, ultimo_uso_en, expira_en,
  revocado_en, motivo_revocacion

sesion_token                  -- cada refresh token de la sesión; solo su hash
  token_hash, sesion_id, creado_en, rotado_en

recuperacion_password
  token_hash, usuario_id, creado_en, expira_en, usado_en

verificacion_email
  token_hash, usuario_id, creado_en, expira_en, usado_en

invitacion
  id, organizacion_id, email, roles, profesional_id (perfil que recibirá), token_hash, invitado_por, creado_en, expira_en,
  aceptada_en, anulada_en; una abierta por email y organización

otp
  id, telefono, codigo_hash, proposito (RESERVA|LOGIN_PACIENTE|VERIFICAR_TELEFONO), intentos, expira_en, usado_en

cuenta_paciente               -- opcional
  id, telefono (único), email, nombre, creado_en
```

## 3. Autenticación

### Personal de la organización
- **USR-01** Login con email + contraseña. Respuesta: *access token* JWT (15 min, en memoria del front) + *refresh token* (30 días, cookie `HttpOnly; Secure; SameSite=Strict`).
- **USR-02** Rotación de refresh token en cada uso. Si se reutiliza un token ya rotado, se revoca **toda la sesión** de ese dispositivo (posible robo). **Tolerancia de 30 s**: si el token anterior llega otra vez dentro de los 30 segundos siguientes a su rotación (dos pestañas o respuesta perdida), se acepta y no se considera robo. El frontend coordina las pestañas para que solo una renueve.
- **USR-03** El JWT contiene: `sub`, `organizacionId` activa, `roles`, `permisosVersion`. Si cambian los permisos de la membresía, se incrementa `permisosVersion` y el siguiente refresh entrega los nuevos. Además, **cada petición** compara `permisosVersion` y el estado de la membresía con los actuales (caché en memoria que se invalida al cambiarlos): un token emitido antes del cambio se rechaza aunque no haya vencido.
- **USR-04** Bloqueo tras 5 intentos fallidos (15 min) y aviso por email al usuario. La pantalla muestra el mismo mensaje exista o no la cuenta, para no revelar quién está registrado.
- **USR-05** Recuperación de contraseña por email (enlace de 1 uso, 30 min). Al cambiarla se cierran todas las sesiones.
- **USR-06** Segundo factor (TOTP con app autenticadora) **opcional** para todos, **recomendado** para `ADMIN`; el superadmin lo tiene obligatorio.
- **USR-07** "Mis sesiones": lista de dispositivos con opción de cerrar cada una o todas.
- Inactividad: el panel cierra la sesión tras 12 h sin uso (configurable por organización: 1 h a 24 h) para computadoras compartidas de recepción.

### Pacientes
- **USR-08** Al reservar online, el paciente valida su teléfono con un **código OTP de 6 dígitos** por WhatsApp (o email si WhatsApp falla; SMS desde M8). Vigencia 10 min, 5 intentos. Un teléfono validado queda recordado en ese navegador 90 días (cookie firmada) para no pedir el código en cada reserva.
  - **Código por email**: verifica el email, no el teléfono. La reserva sigue, pero el teléfono queda sin verificar y **no se muestran los pacientes asociados a ese número** (PAC-04).
  - **Si no se puede enviar por ningún canal** (WhatsApp falla y no hay email), la cita queda `PENDIENTE` con `VERIFICACION_TELEFONO` y recepción llama para confirmarla. Solo lo decide el sistema cuando el envío falla; el paciente no puede elegir saltarse el código.
- **USR-09** Gestión de una cita sin cuenta mediante enlace firmado único (`/c/{token}`) enviado en la confirmación (ver `08_RESERVA_ONLINE`).
- **USR-10** Cuenta de paciente opcional (M8): entra con teléfono + OTP; ve sus próximas citas y el historial en todas las organizaciones donde reservó con ese teléfono (solo datos de agenda, nunca notas clínicas).

## 4. Invitaciones

- **USR-11** El `ADMIN` invita por email indicando roles y, si es profesional, crea o vincula el perfil profesional. La invitación vence en 7 días y se puede reenviar.
- Si el email ya tiene usuario, la invitación crea una nueva membresía; si no, el enlace lleva a crear contraseña.
- Si el email tiene una cuenta **que nunca se confirmó**, no se sabe de quién es: el enlace pide una contraseña nueva y cierra las sesiones de esa cuenta. Así nadie puede registrar el correo de otra persona y esperar a que la inviten.
- **USR-12** Límite de profesionales según el plan (ver `02_PLATAFORMA`). Recepcionistas ilimitados.
- Cuentan los **perfiles activos**, tengan o no usuario. Al invitar a un profesional se crea o elige su perfil, así que ya ocupa su lugar y su horario se puede preparar antes de que acepte (D-51).
- **USR-13** Suspender a un miembro revoca sus sesiones de esa organización de inmediato. No se puede suspender al último `ADMIN`. También invalida su *access token* en la siguiente petición (USR-03), sin esperar los 15 min.

## 5. Matriz de permisos

Leyenda: ✓ todo · **P** solo lo propio (su agenda / sus pacientes) · **A** solo agendas asignadas · — sin acceso.

| Permiso | ADMIN | PROFESIONAL | RECEPCION |
|---|:-:|:-:|:-:|
| `agenda.ver` | ✓ | P (+ ver ocupación de colegas sin detalles) | A |
| `agenda.gestionar` (crear, mover, cancelar citas) | ✓ | P | A |
| `agenda.sobreturno` (forzar cita sobre otra) | ✓ | P | A (configurable) |
| `agenda.bloquear_horario` | ✓ | P | A |
| `horarios.configurar` | ✓ | P | — |
| `pacientes.ver_datos` (nombre, contacto, documento) | ✓ | P | ✓ |
| `pacientes.editar_datos` | ✓ | P | ✓ |
| `pacientes.fusionar_duplicados` | ✓ | — | ✓ |
| `ficha_clinica.ver` | — * | P | — |
| `ficha_clinica.editar` | — * | P | — |
| `ficha_clinica.compartir` | — | P | — |
| `adjuntos.subir` (administrativos: comprobantes, órdenes) | ✓ | ✓ | ✓ |
| `profesionales.editar` (perfil público) | ✓ | P | — |
| `servicios.gestionar` | ✓ | — (P si el ADMIN lo permite: después del MVP) | — |
| `caja.cobrar` | ✓ | P (configurable) | ✓ |
| `caja.abrir_cerrar` | ✓ | — | ✓ |
| `caja.anular_movimiento` | ✓ | — | — |
| `reportes.ver` | ✓ | P | operativos (agenda del día, caja) |
| `reportes.financieros` | ✓ | P (sus ingresos) | — |
| `equipo.gestionar` (invitar, roles) | ✓ | — | — |
| `configuracion.organizacion` | ✓ | — | — |
| `plan.gestionar` | ✓ | — | — |
| `auditoria.ver` | ✓ | P (accesos a sus pacientes) | — |
| `exportar.datos` | ✓ | P | — |

\* **Datos clínicos y el ADMIN**: ser administrador **no** da acceso a la historia clínica. Un ADMIN que también es profesional ve las fichas de sus propios pacientes como cualquier profesional. Para auditorías médicas internas, un profesional puede compartir fichas explícitamente (`ficha_clinica.compartir`), quedando registrado.

### Reglas de alcance
- Mientras no existan citas (M4), `RECEPCION` ve y bloquea la agenda de todos los profesionales: `recepcion_profesional` y la ocupación de colegas llegan con USR-16.
- **USR-14** "Pacientes propios" de un profesional = pacientes con al menos una cita (cualquier estado excepto cancelada sin atención) con ese profesional, o fichas compartidas con él.
- **USR-15** En una clínica, el `ADMIN` puede activar "ficha clínica compartida entre profesionales de la organización" (útil en policlínicos). Queda desactivado por defecto y cada lectura igual se audita.
- **USR-16** Un `PROFESIONAL` en la agenda de un colega solo ve bloques "Ocupado" (sin nombre del paciente), útil para derivar o coordinar.

## 6. Implementación

- Spring Security con `@PreAuthorize("@permisos.tiene('agenda.gestionar')")` + servicio de alcance que agrega automáticamente el filtro por `profesional_id` o agendas asignadas.
- Los permisos efectivos = permisos del rol ∪ `permiso_extra` concedidos − `permiso_extra` denegados.
- El front recibe la lista de permisos efectivos en `GET /api/v1/yo` y oculta botones; el backend **siempre** vuelve a validar.
- Pruebas: una tabla de casos (rol × endpoint × resultado esperado) ejecutada en CI.

## 7. Criterios de aceptación clave

- Una recepcionista asignada solo al Dr. A no puede ver, por la API, citas del Dr. B (respuesta 404).
- Un ADMIN no profesional que abre la ficha de un paciente ve datos administrativos y la sección clínica muestra "Solo visible para el profesional tratante".
- Un refresh token robado y reutilizado provoca el cierre de todas las sesiones de esa familia y un aviso por email.
