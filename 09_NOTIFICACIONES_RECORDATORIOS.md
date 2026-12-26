# 09 — Notificaciones y recordatorios

Mensajes automáticos a pacientes y al personal: confirmaciones, recordatorios con confirmación de asistencia, OTP, lista de espera, recall. Es la función con **mayor impacto en las inasistencias** (estudios con SMS reportan reducciones de hasta ~34 %).

Prefijo de requisitos: **NOT**.

---

## En breve

| | |
|---|---|
| **Qué resuelve** | Avisa a pacientes y personal, y procesa sus respuestas |
| **Módulo de código** | `notificaciones` (reglas) y `mensajeria` (envío) |
| **Depende de** | Agenda, Pagos, Pacientes, Profesionales, Identidad, Plataforma |
| **En el MVP (M0–M6)** | NOT-01 a 14, con el número compartido |
| **Después** | Número propio por clínica (NOT-15) |
| **Lo que no puede fallar** | Ningún recordatorio se pierde ni se duplica; ningún mensaje lleva datos clínicos |

---

## 1. Canales

| Canal | Uso | Proveedor | Costo aproximado |
|---|---|---|---|
| **WhatsApp** | Canal principal en Bolivia | WhatsApp Business Cloud API (Meta) directo o vía un BSP | Por conversación/mensaje de plantilla (categoría *utility* más barata que *marketing*; *authentication* para OTP). Confirmar tarifa vigente para Bolivia. |
| **Email** | Respaldo y para quien lo prefiera; facturas de plataforma | SMTP transaccional (Brevo/SES) | Muy bajo |
| **SMS** | Respaldo opcional si WhatsApp falla (M8) | Proveedor local o internacional | Más caro que WhatsApp |
| **Interno** (panel/push del navegador) | Avisos al personal | Propio (Server-Sent Events + Web Push) | 0 |

**NOT-01** Orden de canales por paciente: `canal_preferido` → si falla la entrega (número sin WhatsApp, error), se usa el siguiente disponible (email, luego SMS si está activo). Se registra el motivo del cambio.

## 2. Modelo de datos

```
plantilla_mensaje
  id, organizacion_id (null = del sistema), evento, canal, idioma, nombre_plantilla_meta,
  categoria_meta (UTILITY|AUTHENTICATION|MARKETING), estado_meta (APROBADA|PENDIENTE|RECHAZADA),
  cuerpo (con variables {{paciente_nombre}}, {{fecha}}, {{hora}}, {{profesional}}, {{sede}},
  {{direccion}}, {{enlace_gestion}}, {{instrucciones}}, {{monto}}), botones (jsonb), activa

regla_recordatorio
  id, organizacion_id, servicio_id (null = todos), offset_minutos (ej. -1440, -120),
  canal, pide_confirmacion, activa

notificacion
  id, organizacion_id, paciente_id, cita_id, evento, canal, destino (teléfono/email enmascarado en logs),
  plantilla_id, variables (jsonb), programada_para, estado (PROGRAMADA|ENVIANDO|ENVIADA|ENTREGADA|
  LEIDA|FALLIDA|CANCELADA), proveedor_mensaje_id, error, intentos, costo_estimado_centavos,
  reemplaza_a (notificacion_id: la que falló en otro canal), enviando_desde, enviada_en, entregada_en, leida_en

respuesta_entrante
  id, organizacion_id, telefono, notificacion_id (si responde a un botón), tipo (BOTON|TEXTO|MEDIA),
  contenido, accion_ejecutada (CONFIRMAR|CANCELAR|REPROGRAMAR|LISTA_ESPERA_ACEPTA|NINGUNA),
  requiere_atencion (bool), atendida_por, creado_en

preferencia_contacto
  paciente_id, acepta_recordatorios, acepta_promociones, baja_en, motivo_baja
```

## 3. Eventos y mensajes

| Evento | Destinatario | Canal | Momento | Botones |
|---|---|---|---|---|
| `OTP` | Paciente | WhatsApp (auth) → email (SMS desde M8) | Inmediato | Copiar código |
| `CITA_CONFIRMADA` | Paciente | Preferido | Inmediato | Gestionar cita · Cómo llegar |
| `CITA_PENDIENTE_APROBACION` | Paciente | Preferido | Inmediato | — |
| `CITA_APROBADA` / `CITA_RECHAZADA` (con propuesta) | Paciente | Preferido | Al decidir | Pagar adelanto (si se pide) · Ver horarios propuestos |
| `SOLICITUD_POR_VENCER` | Recepción | Interno | A la mitad del plazo de respuesta | Abrir solicitud |
| `RECORDATORIO` (24 h) | Paciente | Preferido | Según regla | **Confirmo** · **Necesito cambiar** · **Cancelar** |
| `RECORDATORIO` (2 h) | Paciente | Preferido | Según regla | Cómo llegar |
| `CITA_REPROGRAMADA` | Paciente | Preferido | Inmediato | Gestionar cita |
| `CITA_CANCELADA` (por el consultorio) | Paciente | Preferido | Inmediato | Elegir nueva fecha |
| `PROFESIONAL_RETRASO` | Pacientes del resto del día | WhatsApp | Al activar | — |
| `ADELANTO_PENDIENTE` | Paciente | Preferido | 5 min antes de que expire la retención | Pagar ahora |
| `ADELANTO_RECIBIDO` | Paciente | Preferido | Al confirmar pago | — |
| `LISTA_ESPERA_OFERTA` | Paciente | WhatsApp | Al liberarse hueco | **Sí, reservar** · **No, gracias** |
| `RECALL` | Paciente | Preferido (si aceptó) | 7 días antes de la fecha sugerida | Reservar |
| `ENCUESTA_POST_ATENCION` (M8) | Paciente | Preferido | 2 h después de ATENDIDA | Calificar |
| `NUEVA_RESERVA_ONLINE` | Profesional/recepción | Interno + email resumen | Inmediato / resumen diario 07:00 | — |
| `CANCELACION_PACIENTE` | Profesional/recepción | Interno | Inmediato | — |
| `AGENDA_DEL_DIA` | Profesional | WhatsApp o email | 07:00 (configurable) | Ver agenda |
| `RESPUESTA_REQUIERE_ATENCION` | Recepción | Interno | Inmediato | Abrir chat |

Ejemplo de recordatorio de 24 h (plantilla *utility*):

> Hola {{paciente_nombre}} 👋 Te recordamos tu cita de **{{servicio}}** con **{{profesional}}** mañana **{{fecha}}** a las **{{hora}}** en {{sede}} ({{direccion}}).
> {{instrucciones}}
> ¿Asistirás?
> [Confirmo] [Necesito cambiar] [Cancelar]

**NOT-02** Ningún mensaje incluye diagnóstico ni detalles clínicos (TRV-14). El nombre del servicio se puede reemplazar por "consulta" si el servicio está marcado como `nombre_sensible` (ej. psiquiatría, salud sexual).

## 4. Requisitos

- **NOT-03** Al crear/reprogramar una cita, se programan sus recordatorios según `regla_recordatorio` (tarea de db-scheduler con identificador `notificacion.id`, creada en la misma transacción). Al cancelar o reprogramar, los pendientes se cancelan. **Antes de enviar un recordatorio se vuelve a leer la cita**: si ya no está `CONFIRMADA`, cambió de hora o ya pasó, la notificación pasa a `CANCELADA` y no sale. Los demás avisos comprueban que lo que informan siga siendo cierto (por ejemplo, que la solicitud siga pendiente). Así, un evento atrasado nunca recuerda una cita cancelada.
- **NOT-04** Si la cita se crea con menos anticipación que el recordatorio (ej. reserva para dentro de 3 h), se omite el de 24 h y solo se envía la confirmación (que ya incluye la pregunta de asistencia).
- **NOT-05** Horario silencioso: no se envían mensajes a pacientes entre 21:00 y 07:00 (hora de la sede), salvo OTP y respuestas a una acción del propio paciente. Regla para los mensajes que caen en ese horario:
  - Recordatorio entre las **21:00 y las 23:59** → se adelanta a las **20:00 de ese mismo día**.
  - Recordatorio entre las **00:00 y las 06:59** → sale a las **07:00**, salvo que la cita sea antes de las 08:00; en ese caso sale a las 20:00 del día anterior.
  - Avisos que no son recordatorios (por ejemplo, una cancelación del consultorio) → a las 07:00, salvo que la cita sea antes de las 10:00 del día siguiente; en ese caso salen de inmediato.
- **NOT-06** Respuestas a botones (webhook de WhatsApp):
  - **Confirmo** → `confirmada_en`, respuesta automática "¡Gracias! Te esperamos".
  - **Necesito cambiar** → envía el enlace de gestión para reprogramar.
  - **Cancelar** → pide confirmación ("¿Seguro que quieres cancelar tu cita del jueves 10:00? [Sí, cancelar] [No]") y aplica las reglas de plazo (AGE-15). Si está fuera de plazo, avisa a recepción.
  - **Texto libre** → se guarda como `respuesta_entrante` con `requiere_atencion = true` y aparece en el panel (OPE-12). Respuesta automática: "Recibimos tu mensaje, el consultorio te responderá pronto".
  - **Botones de un mensaje viejo**: si la cita fue reprogramada, la acción se aplica a la cita **vigente** solo después de confirmar con la fecha nueva ("Tu cita ahora es el viernes 11:00. ¿Quieres cancelarla?"). Si ya terminó o se canceló, se responde qué pasó. Nunca se ignora en silencio.
  - **A qué clínica pertenece un texto libre** (número compartido):
    1. Si responde a un mensaje concreto, a la clínica de ese mensaje.
    2. Si no, y el teléfono solo tiene citas de una clínica en los últimos 90 días o futuras, a esa.
    3. Si tiene varias, se le pregunta con botones "¿Para cuál consultorio es tu mensaje?". Mientras no elija, el texto queda en `mensaje_sin_asignar` y **ninguna clínica lo ve**; a las 24 h se borra.
    4. Si no tiene ninguna, se responde cómo contactar a su consultorio y no se guarda el contenido.
- **NOT-07** Webhook seguro: verificación de firma `X-Hub-Signature-256` con `WA_APP_SECRET`; procesamiento idempotente por ID de mensaje; el mensaje se guarda en PostgreSQL, se responde 200 y se procesa después como tarea en segundo plano.
- **NOT-08** Reintentos: 3 intentos con espera exponencial (1, 5, 15 min). Tras fallo definitivo → canal alternativo (NOT-01) y aviso en el panel si es un recordatorio de una cita de hoy o mañana.
  - **Sin respuesta del proveedor**: una notificación con más de 10 min en `ENVIANDO` pasa a `FALLIDA`. Es preferible un aviso repetido que ninguno.
  - **Enviada pero no entregada** (celular apagado): si el recordatorio de 24 h no llega en 3 h, o el de 2 h en 30 min, también pasa a `FALLIDA`.
  - Cada `FALLIDA` crea una notificación **nueva** en el canal siguiente (`reemplaza_a`). Si no hay otro canal, la cita aparece en "Recordatorio no entregado" para llamar (NOT-09).
  - Si después llega la entrega de una `FALLIDA`, se registra la fecha pero no se repite nada.
- **NOT-09** Estados de entrega (enviado, entregado, leído) visibles en el panel de la cita con íconos tipo WhatsApp. Recepción puede filtrar "Citas de mañana sin confirmar" y "Recordatorio no entregado" para llamar. Los estados **solo avanzan**: si "leído" llega antes que "entregado", no se retrocede.
- **NOT-10** Editor de plantillas por organización: puede personalizar el texto de email y mensajes internos; para WhatsApp elige entre plantillas aprobadas del sistema (las plantillas de Meta requieren aprobación previa; la plataforma mantiene un set aprobado con variables suficientes, ej. `{{mensaje_adicional}}` para personalizar).
- **NOT-11** Vista previa con datos de ejemplo y "Enviarme una prueba".
- **NOT-12** Baja: todo mensaje de recall/promoción incluye "Responde BAJA para no recibir más avisos". La palabra BAJA desactiva `acepta_promociones` (no los recordatorios de citas reservadas, que son transaccionales; esos se desactivan desde el enlace de gestión).
- **NOT-13** Contabilización de uso por organización y mes (cupos del plan, `02_PLATAFORMA` PLT-09) y costo estimado para el superadmin.
- **NOT-14** Modo simulado en desarrollo y staging: los mensajes no salen; se ven en una bandeja interna `/dev/mensajes` (similar a Mailpit) con los botones clicables para probar los webhooks.
- **NOT-15** Número de WhatsApp: en el MVP, un **número compartido de la plataforma** con el nombre de la organización en cada mensaje. En plan Clínica (M8) opción de número propio de la organización conectado por *Embedded Signup* de Meta.
- Como el número es compartido, su reputación es un punto único de falla. Por eso se exige:
  - Monitorear la calidad del número y de las plantillas (ROB-13).
  - Tener un número de respaldo verificado (ROB-14).
  - Aplicar límites de frecuencia por paciente y por organización, y ofrecer la opción "número equivocado" (ROB-15).
  - Si WhatsApp falla, cambiar automáticamente a email (*circuit breaker*, ROB-37).

## 5. Tareas en segundo plano

| Grupo | Tareas | Concurrencia |
|---|---|---|
| `eventos` | reenviar las publicaciones de eventos que quedaron incompletas (ROB-01) | 1 |
| `notificaciones` | enviar mensajes (prioridad alta: OTP; normal: confirmaciones; baja: recall) | 10 (respetando límites de Meta) |
| `programador` | programar recordatorios, resumen diario 07:00, recall diario 09:00 | 1 |
| `plazos` | expirar citas `RETENIDA` y cancelar `PENDIENTE` vencidas (cada minuto) | 1 |
| `lista-espera` | buscar candidatos al liberarse un hueco | 2 |
| `webhooks` | procesar entrantes de WhatsApp y pasarela de pago | 5 |
| `mantenimiento` | recalcular inasistencias_12m, marcar NO_ASISTIO automático, limpiar OTP/idempotencia | 1 |

Todo se ejecuta dentro del proceso `api` con **db-scheduler**, que guarda las tareas en PostgreSQL; las repetitivas usan la zona horaria `America/La_Paz`. La **fuente de verdad** es la tabla `notificacion`: una verificación cada 5 min busca notificaciones `PROGRAMADA` vencidas sin tarea y las vuelve a programar. Recordatorios vencidos sin enviar → alerta crítica (ROB-16). El envío usa el `id` de la notificación como clave de idempotencia y la marca `ENVIANDO` antes de llamar al proveedor, para reducir el riesgo de duplicados. Si el proceso se cae justo entre el envío y el registro, la notificación queda en `ENVIANDO`: se espera el webhook hasta 10 min y luego se aplica NOT-08.

## 6. Criterios de aceptación clave

- Una cita creada para mañana 10:00 genera un recordatorio que sale a las 10:00 ±5 min de hoy y otro a las 08:00 de mañana; si se cancela la cita, ninguno sale.
- Pulsar "Confirmo" en WhatsApp muestra el check verde en la agenda abierta en recepción en < 5 s.
- Un recordatorio que debía salir a las 23:30 sale a las 20:00 de ese mismo día; el de 2 h de una cita a las 08:30 (06:30) sale a las 07:00; el de una cita a las 07:30 sale a las 20:00 del día anterior.
- Una notificación detenida en `ENVIANDO` sale por email en ≤ 15 min.
- Pulsar "Cancelar" en el recordatorio de una cita ya reprogramada muestra la fecha nueva y pide confirmar.
- Un texto libre de una paciente con citas en dos clínicas no aparece en ninguna hasta que ella elige.
- Un webhook con firma inválida responde 401 y no se procesa; uno duplicado no genera una segunda acción.
- Ningún mensaje generado por el sistema contiene notas clínicas (prueba automática sobre todas las plantillas).
- Si se borran las tareas programadas, los recordatorios pendientes se reprograman desde la tabla `notificacion` en ≤ 5 min y ninguno se envía dos veces.
- Al pasar el número principal a calidad "baja" (simulado), se activa la alerta y el cambio al número de respaldo se hace desde la configuración, sin desplegar.
