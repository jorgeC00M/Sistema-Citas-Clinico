# 06 — Agenda y citas (núcleo)

El corazón del sistema: cálculo de disponibilidad, ciclo de vida de la cita, prevención de doble reserva, reprogramación, inasistencias y lista de espera.

Prefijo de requisitos: **AGE**.

---

## En breve

| | |
|---|---|
| **Qué resuelve** | Calcula los horarios libres y maneja la cita de principio a fin |
| **Módulo de código** | `agenda` |
| **Depende de** | Profesionales, Pacientes, Pagos, Plataforma |
| **En el MVP (M0–M6)** | AGE-01 a 09, 11 a 16 y 18 a 21 |
| **Después** | Citas recurrentes, cancelación masiva, lista de espera, videoconsulta (AGE-10, 17, 22 a 27) |
| **Lo que no puede fallar** | **Nunca** dos citas en el mismo horario, salvo sobreturno intencional |

---

## 1. Modelo de datos

```
cita
  id, organizacion_id, codigo (C-2026-000123), sede_id, profesional_id, servicio_id,
  paciente_id (null solo en RETENIDA y EXPIRADA),
  inicio, fin (timestamptz), rango tstzrange [inicio_bloqueo, fin_bloqueo)  -- incluye buffers
  modalidad (PRESENCIAL|VIRTUAL), enlace_videollamada,
  estado (ver §3), origen (ONLINE|RECEPCION|PROFESIONAL|WHATSAPP_BOT|LISTA_ESPERA|RECALL),
  es_sobreturno (bool), es_primera_vez (bool), motivo_paciente (texto corto que escribe el paciente),
  notas_internas (visibles solo al personal),
  precio_centavos (copiado del servicio al crear), adelanto_requerido_centavos, pago_estado
  (NO_APLICA|PENDIENTE|PAGADO_PARCIAL|PAGADO|REEMBOLSADO; copia de lo que informa Pagos, nunca se edita aquí),
  motivo_retencion (DATOS|ADELANTO|LISTA_ESPERA), retencion_expira_en,
  pendiente_de (enum[]: APROBACION|ADELANTO|VERIFICACION_PAGO|VERIFICACION_TELEFONO), responder_hasta,
  cierre_automatico (bool), liberada_en, fuera_de_horario (bool), confirmada_en, confirmada_por (PACIENTE|PERSONAL),
  llegada_en, inicio_atencion_en, fin_atencion_en,
  cancelada_en, cancelada_por (PACIENTE|PERSONAL|SISTEMA), motivo_cancelacion,
  reprogramada_desde (cita_id), num_reprogramaciones, serie_id (citas recurrentes),
  token_gestion_hash, creado_por, version, creado_en

cita_recurso
  cita_id, recurso_id, rango tstzrange, activo (bool; se pone en false cuando la cita libera el horario)

serie_cita                         -- citas recurrentes (psicología, fisioterapia, ortodoncia)
  id, regla (RRULE: FREQ=WEEKLY;BYDAY=TU;COUNT=10), creada_por

lista_espera
  id, organizacion_id, paciente_id, servicio_id, profesional_id (null = cualquiera), sede_id,
  desde_fecha, hasta_fecha, franjas_preferidas (MANANA|TARDE|NOCHE|dias[]),
  estado (ACTIVA|OFERTADA|ASIGNADA|EXPIRADA|CANCELADA), prioridad, creado_en

oferta_lista_espera
  id, lista_espera_id, cita_id (la única cita RETENIDA del hueco), enviada_en, expira_en,
  respuesta (ACEPTADA|RECHAZADA|SIN_RESPUESTA|TOMADA_POR_OTRO)

historial_cita
  id, cita_id, estado_anterior, estado_nuevo, cambio (jsonb), usuario_id, origen, creado_en
```

### Restricción anti doble reserva (en la base de datos)

La regla más importante del sistema se garantiza **en PostgreSQL**, no solo en el código:

```sql
CREATE EXTENSION IF NOT EXISTS btree_gist;

ALTER TABLE cita ADD CONSTRAINT cita_sin_solapamiento
  EXCLUDE USING gist (profesional_id WITH =, rango WITH &&)
  WHERE (estado IN ('RETENIDA','PENDIENTE','CONFIRMADA','EN_SALA','EN_ATENCION') AND NOT es_sobreturno);

ALTER TABLE cita_recurso ADD CONSTRAINT recurso_sin_solapamiento
  EXCLUDE USING gist (recurso_id WITH =, rango WITH &&) WHERE (activo);
```

Si dos pacientes intentan tomar el mismo horario al mismo tiempo, uno se guarda y el otro recibe el error de la restricción, que el API traduce a `409 HORARIO_NO_DISPONIBLE` y la página pública responde "Alguien acaba de tomar ese horario. Elige otro:" mostrando horarios actualizados.

Dos restricciones `CHECK` completan la regla: una cita `CONFIRMADA` no puede tener nada en `pendiente_de`, y una `PENDIENTE` debe tener al menos un motivo y un `responder_hasta`.

## 2. Motor de disponibilidad

**AGE-01** `GET /disponibilidad?servicioId&profesionalId?&sedeId?&desde&hasta&modalidad` devuelve horarios de inicio disponibles.

Algoritmo (por profesional que presta el servicio):
1. Tomar los bloques del `horario_semanal` vigentes en el rango, en la zona horaria de la sede, filtrados por servicio y modalidad permitidos.
2. Sumar `excepcion_horario` tipo HORARIO_EXTRA; restar BLOQUEO y feriados en que no trabaja.
3. Restar las citas activas del profesional (con sus buffers) y, si el servicio usa recursos, las franjas en que no quede ningún recurso del tipo requerido libre. Incluye los sobreturnos y los horarios liberados por el personal hace menos de 15 s (`liberada_en`), para que Deshacer siga siendo posible.
4. Generar candidatos cada `intervalo_slots_min` (15 min) alineados al inicio del bloque; un candidato es válido si `[inicio − buffer_antes, inicio + duración + buffer_despues)` cabe completo en un tramo libre.
5. Quitar candidatos anteriores a `ahora + anticipacion_minima` y posteriores a `hoy + anticipacion_maxima_dias`.
6. Si se pidió "cualquier profesional", unir resultados indicando qué profesional(es) están libres en cada horario; al reservar se asigna según la regla de la organización (el de menor ocupación del día por defecto, o rotación).

Al retener un horario online se vuelve a consultar el motor sin caché, además de la restricción de la base. Así se respetan también los sobreturnos y los horarios recién liberados.

Requisitos del motor:
- **AGE-02** Clase Java sin dependencias de Spring ni de la base de datos, en el módulo `agenda` (entrada: horarios, excepciones, citas, reglas; salida: horarios) con **pruebas unitarias exhaustivas**: cruces de medianoche, buffers, feriados, bloques partidos, servicios largos que no caben al final del bloque, zona horaria. Además, pruebas basadas en propiedades con miles de casos aleatorios (jqwik, ROB-18).
- **AGE-03** Caché en memoria (Caffeine) por `organización + profesional + día` (TTL 60 s), invalidada en cada creación/cambio de cita o de horario del profesional. La caché es solo una optimización: si está vacía o desactualizada, se recalcula desde PostgreSQL, y la restricción `EXCLUDE` sigue impidiendo la doble reserva.
- **AGE-04** Para la vista de calendario del paciente: `GET /disponibilidad/dias?mes=2027-01` devuelve qué días tienen al menos un horario (para marcar días en el calendario sin calcular todos los horarios).
- **AGE-05** Rendimiento: < 300 ms p95 para 1 profesional × 14 días.

## 3. Estados de la cita

Camino normal:

```
RETENIDA ──► CONFIRMADA ──► EN_SALA ──► EN_ATENCION ──► ATENDIDA
    └──► PENDIENTE ──┘
```

**Transiciones permitidas.** Es la lista completa: el código y las pruebas se escriben a partir de esta tabla.

| Desde | Hacia | Cuándo |
|---|---|---|
| *(nueva)* | `RETENIDA` | El paciente elige un horario online, o se ofrece un hueco a la lista de espera |
| *(nueva)* | `CONFIRMADA` | La crea el personal, reemplaza a una cita `CONFIRMADA` reprogramada, o por un pago tardío con el horario libre |
| *(nueva)* | `PENDIENTE` | Reemplaza a una cita reprogramada a la que todavía le falta algo (AGE-14) |
| `RETENIDA` | `CONFIRMADA` | No queda nada pendiente: datos completos, adelanto pagado si se pedía y sin aprobación requerida; u oferta aceptada |
| `RETENIDA` | `PENDIENTE` | Requiere aprobación, el paciente subió un comprobante por verificar, o no se pudo verificar su teléfono (USR-08) |
| `RETENIDA` | `EXPIRADA` | Vence el tiempo, el paciente vuelve atrás o rechaza la oferta |
| `PENDIENTE` | `CONFIRMADA` | Se resuelve el **último** motivo de `pendiente_de` |
| `PENDIENTE` | `CANCELADA` | El personal la rechaza, el paciente la cancela o vence `responder_hasta` (cancela el sistema y avisa) |
| `PENDIENTE` | `REPROGRAMADA` | Se acuerda otro horario |
| `CONFIRMADA` | `EN_SALA` | El paciente llega |
| `CONFIRMADA` | `EN_ATENCION` | El profesional lo atiende sin pasar por recepción |
| `CONFIRMADA` | `CANCELADA` · `REPROGRAMADA` | Paciente dentro del plazo, o personal |
| `CONFIRMADA` | `NO_ASISTIO` | No llegó |
| `CONFIRMADA` | `ATENDIDA` | Cierre automático en consultorios que no usan check-in (AGE-20). Marca `cierre_automatico` y no firma la nota |
| `EN_SALA` | `EN_ATENCION` | El profesional inicia |
| `EN_SALA` | `CONFIRMADA` · `CANCELADA` | Se marcó por error · el paciente se fue sin ser atendido |
| `EN_ATENCION` | `ATENDIDA` · `EN_SALA` | Termina · se inició por error |
| `NO_ASISTIO` | `EN_SALA` | El mismo día: llegó tarde o se marcó por error, si el horario sigue libre o como sobreturno |
| `NO_ASISTIO` | `ATENDIDA` | Corrección del personal durante 7 días, con motivo: sí vino y no se registró |
| `ATENDIDA` | `NO_ASISTIO` | Corrección del personal durante 7 días, con motivo: no vino. Solo si no tiene nota firmada ni cobros en el consultorio |
| `CANCELADA` · `REPROGRAMADA` | estado anterior | Solo el botón **Deshacer** del personal, hasta 15 s después y si el horario sigue libre (OPE-11). Al deshacer una reprogramación, la cita nueva se cancela |

`EXPIRADA` es final. `ATENDIDA`, `NO_ASISTIO`, `CANCELADA` y `REPROGRAMADA` también lo son al vencer los plazos de corrección de la tabla.

| Estado | Significado | Ocupa horario |
|---|---|---|
| `RETENIDA` | Horario apartado por unos minutos. El motivo está en `motivo_retencion` y la duración depende de él (ver abajo) | Sí |
| `PENDIENTE` | Reservada, pero falta algo: `pendiente_de` dice qué y `responder_hasta` hasta cuándo se espera | Sí |
| `CONFIRMADA` | Confirmada | Sí |
| `EN_SALA` | El paciente llegó (check-in) | Sí |
| `EN_ATENCION` | El profesional inició la consulta | Sí |
| `ATENDIDA` | Terminada | No: si terminó antes, el resto del tiempo queda libre |
| `NO_ASISTIO` | No vino | Libera |
| `CANCELADA` | Cancelada por paciente, personal o sistema | Libera |
| `EXPIRADA` | La retención venció o se abandonó | Libera |
| `REPROGRAMADA` | Se movió a otra fecha; apunta a la nueva cita | Libera |

**Duración de la retención**

| `motivo_retencion` | Duración | Qué se espera |
|---|---|---|
| `DATOS` | 7 min; al enviar el primer código de verificación se extiende hasta que ese código venza (10 min), una sola vez | Que el paciente complete sus datos y verifique su teléfono |
| `ADELANTO` | 15 min para pagar desde que se muestra el QR (`expiracion_retencion_min`), y 2 más de margen antes de liberar el horario | El pago o el comprobante |
| `LISTA_ESPERA` | 20 min | La respuesta a la oferta |

**Plazo de una solicitud pendiente** (`responder_hasta`)

- Vence `respuesta_solicitud_horas` (24 h) después de pedirla o `respuesta_minima_antes_horas` (3 h) antes de la cita, lo que ocurra primero. Nunca da menos de 30 min al personal.
- Recepción recibe un aviso al llegar y otro a la mitad del plazo; "Hoy" muestra primero las que vencen antes.
- Si vence esperando `VERIFICACION_PAGO`, la cita se cancela pero el pago sigue en verificación: si resulta válido, se trata como pago tardío.

**Adelanto y aprobación a la vez**: primero se aprueba y después se cobra, para no devolver dinero de solicitudes rechazadas. La cita pasa a `PENDIENTE` con `APROBACION`; al aprobarla, el motivo cambia a `ADELANTO`, se crea el cobro, el paciente recibe el enlace para pagar y se calcula un nuevo `responder_hasta`.

- Mientras el motivo es `DATOS` todavía no se sabe quién reserva: `paciente_id` puede estar vacío **solo** en `RETENIDA` y `EXPIRADA`, y una restricción `CHECK` lo garantiza en los demás estados. El código `C-2026-…` se asigna al salir de `RETENIDA`.
- El personal ve estos horarios como "Reservando…".
- Al intentar tomar un horario, primero se marcan como expiradas las retenciones ya vencidas; no se depende de que la tarea programada haya pasado.
- **Pago tardío**: una cita expirada no se reactiva. Si el horario sigue libre, se crea una **cita nueva** `CONFIRMADA` con los mismos datos; si no, el pago queda como crédito (`10_PAGOS_CAJA`).

> Nota de diseño: "confirmada por el paciente" se guarda en `confirmada_en / confirmada_por`. Una cita creada por recepción nace `CONFIRMADA` (el personal ya habló con el paciente); una online nace `CONFIRMADA` salvo que requiera aprobación o adelanto. El botón "Confirmo asistencia" del recordatorio llena `confirmada_en` y la agenda lo muestra con un check verde.

**AGE-06** Las transiciones se validan en un único servicio de dominio (`CitaEstadoService`); cualquier transición no listada devuelve `409 TRANSICION_INVALIDA`. El servicio bloquea la fila de la cita (`SELECT … FOR UPDATE`) y valida el estado **después** de bloquearla: si el pago llega en el mismo segundo en que vence la retención, uno de los dos espera y luego actúa según lo que encuentre. Cada cambio queda en `historial_cita` y genera eventos (`CitaConfirmada`, `CitaCancelada`, …; lista completa en `15_PRUEBAS_Y_CALIDAD` §2). Los eventos se escriben en `event_publication` **en la misma transacción** que el cambio de la cita (ROB-01) y sus consumidores son idempotentes (ROB-02): si el proceso se detiene, al volver se programan los recordatorios pendientes, una sola vez.

## 4. Requisitos — Crear citas

- **AGE-07** Desde el panel: clic en un hueco del calendario → panel lateral con paciente (buscar o alta rápida), servicio (duración sugerida), profesional, sede, notas → Guardar. Debe tomar **menos de 20 segundos** para un paciente existente.
- **AGE-08** El personal puede elegir cualquier hora (no solo los slots de 15 min) y extender la duración.
- **AGE-09** **Sobreturno** (permiso `agenda.sobreturno`): agendar encima de otra cita, con advertencia y confirmación. El servidor marca `es_sobreturno = true` (no aplica la restricción) **solo si realmente se cruza con otra cita activa**. Se ve con borde punteado en la agenda. Habitual en consultorios con pacientes de urgencia. Una cita fuera de horario que no se cruza con ninguna usa el mismo permiso, pero se guarda como cita normal con `fuera_de_horario = true`: sí ocupa el horario y nadie puede agendar encima sin saberlo.
- **AGE-10** Citas recurrentes: "Repetir cada semana / cada 2 semanas / mensual, N veces o hasta fecha". Antes de crear muestra cuáles fechas están libres y cuáles chocan (para elegir otra hora en esas).
- **AGE-11** Reserva online: ver `08_RESERVA_ONLINE`. Usa el mismo servicio de dominio que el panel.
- **AGE-12** Al crear, se copia el precio vigente del servicio (cambios de precio posteriores no afectan citas ya tomadas).
- **AGE-13** Validaciones al crear: paciente no bloqueado (online), no más de 1 cita activa del mismo paciente con el mismo profesional el mismo día (advertencia en panel, bloqueo online), límite de citas futuras activas por paciente online (por defecto 3).

## 5. Requisitos — Cambios

- **AGE-14** Reprogramar desde el panel: arrastrar y soltar en el calendario o "Cambiar fecha" (muestra disponibilidad). Se crea una **nueva cita** y la anterior pasa a `REPROGRAMADA`; los pagos/adelantos se transfieren a la nueva. Ambos cambios van en una sola transacción, y la anterior libera su horario primero, para poder moverla solo unos minutos. Se notifica al paciente. **La cita nueva hereda `pendiente_de`**: mover una cita sin aprobar o sin pagar no la confirma, y se calcula un nuevo `responder_hasta`. El personal con permiso puede aprobarla en el mismo paso.
- **AGE-15** El paciente puede reprogramar o cancelar desde su enlace de gestión hasta `cancelacion_minima_horas` antes y hasta `max_reprogramaciones` veces. Después de ese plazo ve "Para cambios comunícate al {WhatsApp}". Si el servicio requiere aprobación, el horario nuevo vuelve a quedar `PENDIENTE` de `APROBACION`.
- **AGE-16** Cancelar exige motivo (lista: "El paciente avisó", "Profesional no disponible", "Duplicada", "Otro"). Si hubo adelanto, se aplica la política de `10_PAGOS_CAJA`.
- **AGE-17** Cancelación masiva por imprevisto del profesional (ej. emergencia): seleccionar día o rango → se cancelan o se marcan "por reprogramar" y se envía a cada paciente un mensaje con enlace para elegir nueva fecha con prioridad.

## 6. Requisitos — Día de atención

- **AGE-18** Check-in: recepción marca "Llegó" → `EN_SALA`, se registra la hora. El profesional ve en su lista "Sala de espera (2)" y el tiempo que lleva esperando cada paciente.
- **AGE-19** El profesional pulsa "Atender" → `EN_ATENCION`, abre la ficha y la nota clínica; "Terminar" → `ATENDIDA` (y ofrece cobrar si hay saldo, y agendar control).
- **AGE-20** Marcado de inasistencia y cierre del día:
  - A los 30 min después del fin de la cita, si sigue `CONFIRMADA` sin check-in, aparece en "Por marcar" para recepción. Una hora antes del cierre se avisa cuántas quedan.
  - Al cierre del día (23:00), el sistema marca `NO_ASISTIO` las que siguen `CONFIRMADA`. Está desactivado por defecto en consultorios que no usan check-in, donde quedan `ATENDIDA`. En ambos casos se guarda `cierre_automatico = true` y se ve "Cerrada automáticamente".
  - El personal puede corregir ambos resultados durante **7 días**, con motivo y auditoría. La corrección actualiza las inasistencias (PAC-08) y avisa a Pagos para revisar el adelanto.
  - Las citas que quedaron `EN_SALA` o `EN_ATENCION` **no se cierran solas**: aparecen en "Sin cerrar" al abrir el día siguiente, y el personal indica si se atendió o si el paciente se fue.
- **AGE-21** Indicadores en la agenda: primera vez, confirmó (check verde), no confirmó (reloj), adelanto pagado (moneda), alergia grave (alerta), inasistencias previas, sobreturno, virtual (cámara).

## 7. Lista de espera (M8)

- **AGE-22** El paciente se anota desde la reserva online cuando no hay horario que le sirva ("Avísame si se libera algo antes del 15/01, en la mañana") o recepción lo anota desde el panel.
- **AGE-23** Cuando una cita se cancela/reprograma/expira y libera un hueco **dentro de los próximos 7 días**, una tarea en segundo plano (15 s después, cuando ya no se puede deshacer) busca coincidencias en la lista de espera (servicio que cabe en el hueco, profesional, sede, franja) ordenadas por prioridad y antigüedad.
- **AGE-24** Envía la oferta por WhatsApp al primero: "Se liberó un horario el jueves 15:30 con la Dra. Rojas. ¿Lo quieres? [Sí, reservar] [No, gracias]". El hueco queda **reservado para esa persona 20 min** (cita `RETENIDA` con origen `LISTA_ESPERA`). Si no responde o rechaza, pasa al siguiente. Máximo 3 ofertas por hueco; después queda libre para todos.
- **AGE-25** Si el hueco está a menos de 3 horas, se ofrece a los 3 primeros en simultáneo. El hueco se retiene **una sola vez**, con una cita `RETENIDA` sin paciente, y las tres ofertas apuntan a ella (`oferta_lista_espera.cita_id`). El primero que acepta se queda con la cita, con la fila bloqueada; los demás pasan a `TOMADA_POR_OTRO`, reciben "Ese horario ya fue tomado" y siguen en la lista.
- **AGE-26** Indicador para el administrador: huecos liberados vs. huecos recuperados con lista de espera (meta de referencia: 50 % a 60 días).

## 8. Videoconsulta (M8)

- **AGE-27** Servicios con modalidad virtual generan un enlace de videollamada al confirmar (Jitsi autoalojado o enlace manual de Google Meet/Zoom que el profesional pega). El enlace se envía en la confirmación y 15 min antes.

## 9. Endpoints principales

| Método | Ruta | Descripción |
|---|---|---|
| GET | `/disponibilidad`, `/disponibilidad/dias` | Motor de disponibilidad |
| GET | `/citas?desde&hasta&profesionalId&estado&sedeId` | Agenda (vista calendario/lista) |
| POST | `/citas` (Idempotency-Key) | Crear |
| GET/PATCH | `/citas/:id` | Detalle / notas internas |
| POST | `/citas/:id/reprogramar` | `{ inicio, profesionalId? }` |
| POST | `/citas/:id/cancelar` | `{ motivo }` |
| POST | `/citas/:id/confirmar` · `/llegada` · `/iniciar` · `/finalizar` · `/no-asistio` | Transiciones |
| POST | `/citas/cancelacion-masiva` | `{ profesionalId, desde, hasta, accion }` |
| POST | `/citas/series` | Recurrentes |
| GET/POST/DELETE | `/lista-espera` | |
| GET | `/agenda/sala-espera?sedeId` | Pacientes en sala |

Eventos en tiempo real (Server-Sent Events): `cita.creada`, `cita.actualizada`, `cita.estado` por organización y profesional, para que la agenda abierta en recepción y en el consultorio se actualice sola cuando llega una reserva online.

## 10. Criterios de aceptación clave

- Prueba de carga: 50 peticiones simultáneas para el mismo horario → exactamente **1** cita creada, 49 respuestas 409.
- Una cita de 45 min + 10 min buffer a las 09:00 hace que el siguiente horario ofrecido sea 10:00 (con intervalo de 15 min) y nunca 09:45.
- Un hueco liberado a las 10:00 para el día siguiente se ofrece automáticamente a la primera persona en lista de espera en menos de 1 minuto.
- Una cita marcada `NO_ASISTIO` por el cierre automático se puede corregir a `ATENDIDA` al día siguiente, y la inasistencia se descuenta.
- Reprogramar una cita `PENDIENTE` de aprobación deja la nueva también `PENDIENTE`.
- Una solicitud sin respuesta se cancela como mínimo 3 horas antes de la cita, salvo que se haya pedido con menos anticipación.
- Una cita fuera de horario impide crear otra normal en la misma hora.
- Si el pago y el vencimiento de la retención ocurren a la vez, en cualquier orden, el resultado es una sola cita o un crédito, nunca un pago perdido.
- Reprogramar una cita con adelanto pagado mantiene el pago asociado a la nueva cita.
- La agenda abierta en dos computadoras muestra una nueva reserva online en ambas en menos de 5 segundos sin recargar la página.
- Si el proceso `api` se detiene de golpe justo después de crear citas, al volver a arrancar todas tienen sus recordatorios programados una sola vez (ROB-20).
- Un cambio de estado de cita y su evento se guardan juntos o no se guarda ninguno (prueba que fuerza un error después de escribir la cita).
