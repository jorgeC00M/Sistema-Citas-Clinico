# 08 — Reserva online (lado del paciente)

Lo que ve y usa el paciente: página pública de reservas, flujo de reserva sin cuenta, gestión de su cita y widget para la web del consultorio.

Prefijo de requisitos: **RES**.

---

## En breve

| | |
|---|---|
| **Qué resuelve** | El paciente reserva y gestiona su cita sin llamar ni crear cuenta |
| **Módulo de código** | `reservapublica` y frontend `app/(publico)` |
| **Depende de** | Agenda, Profesionales, Pacientes, Pagos, Identidad |
| **En el MVP (M0–M6)** | RES-01 a 06 y 08 a 18 |
| **Después** | Adelanto, directorio con opiniones, bot de WhatsApp (RES-07, 19 a 23) |
| **Lo que no puede fallar** | Un horario mostrado como reservado queda realmente reservado |

---

## 1. Objetivos

- Que el paciente pueda reservar **a cualquier hora, desde el celular, en menos de 1 minuto** y sin crear cuenta.
- Que el consultorio deje de recibir llamadas y mensajes solo para preguntar "¿tiene espacio el jueves?".
- Que el paciente reciba claridad: precio, dirección, cómo llegar, qué llevar, cómo cancelar.

## 2. URLs públicas

| URL | Contenido |
|---|---|
| `/r/{slug-organizacion}` | Página de la organización: logo, descripción, sedes, profesionales, servicios, botón "Reservar" |
| `/r/{slug-organizacion}/{slug-profesional}` | Perfil del profesional y su calendario |
| `/r/{slug-organizacion}?servicio={id}` | Reserva con servicio preseleccionado (para enlaces en Facebook, Instagram, recall) |
| `/c/{token}` | Gestión de una cita (ver, confirmar, reprogramar, cancelar, agregar al calendario) |
| `/embed/{slug}` | Versión para incrustar en iframe (widget) |

Las páginas se renderizan del lado del servidor (Next.js) para que carguen rápido con 4G y aparezcan en Google (metadatos, Open Graph para que el enlace se vea bonito al compartirlo por WhatsApp, datos estructurados `schema.org/MedicalClinic` y `Physician`).

## 3. Flujo de reserva

```
1. Servicio ─► 2. Profesional ─► 3. Fecha y hora ─► 4. Tus datos ─► 5. Verificar teléfono ─► 6. (Pagar adelanto) ─► 7. Confirmación
```

- **RES-01 Paso 1 — Servicio**: lista agrupada por categoría con duración y precio (si se muestra). Si la organización tiene un solo servicio online, se salta el paso. Buscador si hay más de 8.
- **RES-02 Paso 2 — Profesional**: tarjetas con foto, especialidad y "Próximo horario: mañana 09:30". Opción "Cualquier profesional disponible" (clínicas). Se salta si hay uno solo. Si hay varias sedes, filtro de sede antes o junto con este paso.
- **RES-03 Paso 3 — Fecha y hora**:
  - Tira de los próximos 7 días con días sin horario en gris + botón calendario mensual.
  - Horarios agrupados en **Mañana / Tarde / Noche** en botones grandes.
  - Muestra la zona horaria solo si el navegador del paciente está en otra zona (pacientes en el exterior que reservan para un familiar).
  - Si no hay horarios en 14 días: "No hay horarios disponibles pronto" + **"Avísame si se libera un horario"** (lista de espera, AGE-22) + botón WhatsApp del consultorio.
- **RES-04 Retención temporal**: al elegir un horario se crea una cita `RETENIDA` por **7 minutos**, todavía sin paciente, para que nadie más tome el horario mientras completa sus datos. Si hay adelanto, al mostrar el QR empieza un nuevo plazo de 15 minutos (`06_AGENDA_CITAS` §3). Contador visible. Al vencer, se libera (tarea programada) y se avisa en pantalla. Al enviar el primer código de verificación, la retención se extiende hasta que ese código venza (10 min), una sola vez, para que un código válido nunca llegue tarde. Pedir otro código no la extiende de nuevo.
- **RES-05 Paso 4 — Tus datos**: teléfono (con +591 por defecto y selector de país), nombre, apellido, y los campos que la organización haya marcado obligatorios (CI, fecha de nacimiento, email). "¿Para quién es la cita?" (yo / otra persona → datos del paciente y parentesco). Motivo de consulta opcional (máx. 200 caracteres, con aviso de no escribir información sensible). Casilla de aceptación de la política de privacidad (obligatoria) y de recordatorios (marcada por defecto, editable).
- **RES-06 Paso 5 — Verificar teléfono**: OTP de 6 dígitos por WhatsApp (ver USR-08). Autocompletado del código en Android (WebOTP). Si el teléfono ya fue verificado en ese navegador, se salta. Al verificar, si el teléfono tiene pacientes asociados en la organización, se ofrece elegir el paciente (PAC-04) y se precargan datos. Si WhatsApp falla se ofrece recibirlo por email; si tampoco es posible, la solicitud queda por confirmar por teléfono (USR-08).
- **RES-07 Paso 6 — Adelanto** (solo si el servicio o la regla de inasistencias lo exige): ver `10_PAGOS_CAJA`. Muestra monto, QR para escanear con la app del banco, botón "Descargar QR" (para pagar desde el mismo celular) y estado "Esperando pago…" que cambia solo al recibir el webhook. Si vence el tiempo, la página ofrece "¿Ya pagaste? Sube tu comprobante", disponible 24 h (PAG-01). Si el servicio también requiere aprobación, este paso no aparece: el pago se pide después de aprobar (`06_AGENDA_CITAS` §3).
- **RES-08 Paso 7 — Confirmación**: resumen (código, servicio, profesional, fecha, hora, dirección con mapa, instrucciones previas, política de cancelación), botones **Agregar a mi calendario** (archivo .ics y enlace Google Calendar), **Cómo llegar**, **Compartir** y **Gestionar mi cita**. Se envía la misma información por WhatsApp (o email).
- **RES-09** Validaciones del lado servidor en el paso final: la retención sigue vigente y pertenece a esa misma sesión del navegador, reglas de anticipación, límite de citas activas, paciente no bloqueado. Idempotencia por `Idempotency-Key` (TRV-04).
- **RES-10** Si la organización exige aprobación (`requiere_aprobacion`), la confirmación dice "Solicitud recibida. Te confirmaremos por WhatsApp" y la cita queda `PENDIENTE`. Recepción la aprueba, la rechaza o propone otro horario. La página dice hasta cuándo responderá el consultorio (`responder_hasta`).

### Criterios de rendimiento y facilidad
- Todo el flujo en **≤ 6 pantallas** y **< 60 s** para un paciente nuevo, medido con usuarios de prueba.
- Peso de la página inicial < 200 KB de JavaScript; funciona con conexión 3G lenta.
- Botones táctiles ≥ 44 px; textos ≥ 16 px; sin necesidad de zoom.

## 4. Gestión de la cita por el paciente (`/c/{token}`)

- **RES-11** El token es aleatorio (32 bytes), se guarda hasheado, es único por cita y deja de servir 30 días después de la cita. Para acciones (cancelar/reprogramar) se exige además que el enlace se abra desde el teléfono verificado **o** confirmar con OTP si el navegador no lo tiene recordado. Si la cita fue reprogramada, el enlace anterior lleva a la **cita vigente**, siguiendo `reprogramada_desde`, y avisa que la fecha cambió.
- **RES-12** Acciones: **Confirmar asistencia**, **Reprogramar** (abre el selector de horarios del mismo servicio y profesional, respetando AGE-15), **Cancelar** (motivo opcional; muestra la política del adelanto antes de confirmar), **Agregar al calendario**, **Cómo llegar**, **Contactar por WhatsApp** al consultorio.
- **RES-13** Fuera del plazo permitido, los botones se reemplazan por el contacto del consultorio, explicando por qué.

## 5. Página de la organización y perfiles

- **RES-14** Página de la organización: logo, portada opcional, descripción, especialidades, sedes con mapa y horarios de atención, lista de profesionales y servicios, teléfono y WhatsApp, redes sociales, botón fijo "Reservar cita".
- **RES-15** Perfil del profesional: foto, título, especialidades, matrícula, biografía, idiomas, sedes, servicios y precios, calendario de próximos horarios directamente en la página.
- **RES-16** Personalización (plan con `MARCA_PROPIA`): color principal, logo, sin la marca "ProLlajta"; en plan Gratis aparece "Reservas con ProLlajta" en el pie.
- **RES-17** Material de difusión generado por el sistema: **código QR imprimible** (A5 para el mostrador, sticker), texto sugerido para la biografía de Instagram/Facebook y para el mensaje automático de WhatsApp Business del consultorio ("Para reservar tu cita las 24 horas entra a: …").

## 6. Widget para la web propia

- **RES-18** Código para copiar y pegar: botón flotante "Reservar cita" que abre el flujo en un modal (`<script src=".../widget.js" data-org="slug">`) o iframe incrustado (`/embed/{slug}`). Ajusta su altura automáticamente.

## 7. Directorio público (M8)

- **RES-19** Buscador `prollajta.bo/buscar?especialidad=odontologia&ciudad=cochabamba` que lista profesionales con reservas online activas y opción de aparecer (opt-in del profesional), ordenados por próximo horario disponible y cercanía.
- **RES-20** Opiniones verificadas: solo pacientes con cita `ATENDIDA` pueden opinar (enlace enviado 2 h después de la atención). El profesional puede responder; puede **reportar** opiniones ofensivas (las revisa el superadmin) pero no borrar las negativas — transparencia frente a una crítica frecuente a otros directorios.

## 8. Bot de WhatsApp para reservar (M8)

- **RES-21** El paciente escribe al número de WhatsApp de ProLlajta (o al de la organización si contrata número propio) y un flujo guiado con botones y listas de WhatsApp le permite: reservar (servicio → día → hora), ver sus citas, cancelar o reprogramar. Usa los mismos endpoints de reserva pública.
- **RES-22** En cualquier momento el paciente puede escribir "hablar con alguien" → la conversación se marca para recepción en el panel (OPE-12) y el bot deja de responder durante 24 h en ese chat.
- **RES-23** Sin IA generativa en la primera versión del bot (flujo determinista, predecible y sin riesgo de respuestas médicas). Ver `12_DECISIONES_Y_PENDIENTES`.

## 9. Endpoints públicos (`/api/v1/publico/...`, sin login, con rate limit TRV-08)

| Método | Ruta | Descripción |
|---|---|---|
| GET | `/publico/organizaciones/:slug` | Datos públicos, sedes, profesionales, servicios |
| GET | `/publico/organizaciones/:slug/disponibilidad` | Proxy público del motor (solo slots, sin datos de otras citas) |
| POST | `/publico/retenciones` | Retener un horario → `{ retencionId, expiraEn }` |
| DELETE | `/publico/retenciones/:id` | Liberar si el paciente vuelve atrás |
| POST | `/publico/otp` · `/publico/otp/verificar` | Teléfono |
| POST | `/publico/citas` | Confirmar la reserva (Idempotency-Key) |
| GET | `/publico/citas/:token` | Ver cita |
| POST | `/publico/citas/:token/confirmar` · `/cancelar` · `/reprogramar` | Gestión |
| POST | `/publico/lista-espera` | Anotarse |
| GET | `/publico/citas/:token/calendario.ics` | Archivo de calendario |

Protección anti-abuso: rate limit por IP y teléfono, retenciones máximas simultáneas por IP (3), y desafío invisible anti-bots (Cloudflare Turnstile) solo cuando se detecta abuso.

## 10. Criterios de aceptación clave

- Un paciente nuevo reserva desde un celular Android de gama media con 4G en menos de 60 s.
- Si el paciente cierra la página en el paso 4, el horario vuelve a estar disponible para otros en ≤ 8 min.
- El enlace de gestión permite reprogramar dentro del plazo y, fuera del plazo, solo muestra el contacto del consultorio.
- Compartir `prollajta.bo/r/dra-rojas` por WhatsApp muestra la vista previa con foto, nombre y especialidad.
