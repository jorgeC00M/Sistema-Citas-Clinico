# 02 — Plataforma (SaaS)

Cómo se crean, configuran, cobran y administran las organizaciones que usan el sistema.

Prefijo de requisitos: **PLT**.

---

## En breve

| | |
|---|---|
| **Qué resuelve** | Alta de clínicas, planes, cobro mensual y configuración |
| **Módulo de código** | `plataforma` |
| **Depende de** | Ninguno de negocio |
| **En el MVP (M0–M6)** | PLT-01 a 09, 11, 12, 15 (carga inicial) y 18 |
| **Después** | Cambio de plan, superadmin completo, cancelación, licencias (PLT-10, 13, 14, 16, 17, 19) |
| **Lo que no puede fallar** | Al vencer un plan nunca se borran datos |

---

## 1. Actores

| Actor | Descripción |
|---|---|
| **Superadministrador** | Equipo de ProLlajta. Gestiona organizaciones, planes, cobros y soporte. |
| **Dueño / Administrador de organización** | El médico que trabaja solo o el administrador de la clínica. Configura todo dentro de su organización. |

## 2. Modelo de datos

```
especialidad (global)
  codigo, nombre, perfil, orden

plan (global)
  codigo (GRATIS|PROFESIONAL|CLINICA), nombre, precio_mensual_centavos, precio_anual_centavos,
  max_profesionales, max_sedes, max_citas_mes (null = ilimitado), max_whatsapp_mes, orden

plan_funcion (global)
  plan, funcion (enum); si no hay fila, el plan no la incluye

organizacion
  id, nombre, slug (único, para la URL pública), tipo (CONSULTORIO|CLINICA),
  perfil (MEDICO|ODONTOLOGICO|MIXTO|OTRO), modulos (enum[]), especialidad, ciudad,
  nit (opcional), razon_social, telefono, email, logo_id, color_primario (M5),
  slug_cambiado_en, datos_completados_en, version,
  zona_horaria (default America/La_Paz), moneda (default BOB), pais (default BO),
  estado (ACTIVA|SUSPENDIDA|CANCELADA), motivo_suspension, cancelada_en, creado_en

slug_anterior
  slug, organizacion_id, expira_en          -- redirige 90 días (PLT-04)

archivo
  id, organizacion_id, uso (LOGO|COMPROBANTE), tipo, contenido (hasta 5 MB, D-47), creado_en

suscripcion
  organizacion_id, plan, periodo (MENSUAL|ANUAL), inicio, fin (null en GRATIS),
  estado (EN_PRUEBA|VIGENTE|EN_GRACIA|GRATIS|CANCELADA), gracia_hasta, ultimo_aviso
  una sola suscripción por organización; los cambios quedan en auditoría

pago_suscripcion
  id, organizacion_id, plan, periodo, monto_centavos, metodo (QR|TRANSFERENCIA), referencia, comprobante_id,
  estado (PENDIENTE|CONFIRMADO|RECHAZADO), motivo_rechazo, resuelto_por, resuelto_en, alertado_en
  uno PENDIENTE por organización como máximo

configuracion_organizacion   (1 a 1 con organizacion; ver sección 5)

uso_mensual
  organizacion_id, mes (aaaa-mm), citas_creadas, whatsapp_enviados, sms_enviados
```

### Estados

La **organización** solo dice si puede operar. Todo lo relativo al plan, la prueba y las fechas está en la **suscripción** (D-42).

| Organización: desde | Hacia | Cuándo |
|---|---|---|
| *(nueva)* | `ACTIVA` | Se registra |
| `ACTIVA` | `SUSPENDIDA` | La suspende el superadmin, con motivo |
| `SUSPENDIDA` | `ACTIVA` | La reactiva el superadmin; la suscripción sigue como estaba |
| `ACTIVA` · `SUSPENDIDA` | `CANCELADA` | El dueño cancela la cuenta (PLT-17) |
| `CANCELADA` | `ACTIVA` | El dueño vuelve dentro de los 90 días de solo lectura; entra en `GRATIS` |

| Suscripción: desde | Hacia | Cuándo |
|---|---|---|
| *(nueva)* | `EN_PRUEBA` | Se registra |
| `EN_PRUEBA` | `VIGENTE` · `GRATIS` | Paga · pasan 30 días sin pagar |
| `VIGENTE` | `EN_GRACIA` | Llega la fecha de fin sin renovar |
| `EN_GRACIA` | `VIGENTE` · `GRATIS` | Paga · pasan 7 días sin pago en revisión (PLT-08) |
| `GRATIS` | `VIGENTE` | Contrata un plan |
| cualquiera | `CANCELADA` | Se cancela la organización |
| `CANCELADA` | `GRATIS` | La organización vuelve dentro de los 90 días |

## 3. Planes propuestos (precios a validar)

| Función | **Gratis** | **Profesional** | **Clínica** |
|---|---|---|---|
| Precio orientativo | Bs 0 | Bs 120/mes | Bs 350/mes (+ Bs 60 por profesional extra sobre 5) |
| Profesionales | 1 | 1 | hasta 5 incluidos |
| Sedes | 1 | 2 | ilimitadas |
| Citas al mes | 60 | ilimitadas | ilimitadas |
| Página pública de reservas | ✓ (con marca ProLlajta) | ✓ (sin marca) | ✓ (sin marca, colores propios) |
| Recordatorios por email | ✓ | ✓ | ✓ |
| Recordatorios por WhatsApp | — | 300/mes | 1.500/mes |
| Ficha clínica básica | ✓ | ✓ | ✓ |
| Adelanto con QR | — | ✓ | ✓ |
| Lista de espera automática | — | ✓ | ✓ |
| Caja y reportes | básico | ✓ | ✓ + comisiones por profesional |
| Recursos (sillones, salas) | — | — | ✓ |
| Odontograma | — | ✓ | ✓ |
| Soporte | email | WhatsApp | WhatsApp prioritario |

Prueba gratuita: **30 días** al registrarse: una clínica prueba el plan Clínica y un consultorio, el Profesional (D-50). Al terminar, pasa a Gratis si no paga (no se bloquea ni se pierden datos).

Funciones (enum `funcion`): `RESERVA_ONLINE, MARCA_PROPIA, WHATSAPP, PAGOS_QR, LISTA_ESPERA, CAJA, REPORTES_AVANZADOS, RECURSOS, MULTISEDE, ODONTOGRAMA, COMISIONES, API_EXTERNA`.

## 4. Requisitos

### Registro y alta
- **PLT-01** Registro público en `/registro`: nombre, email, teléfono, contraseña, tipo (consultorio o clínica), especialidad principal, ciudad. Crea la organización `ACTIVA`, el usuario dueño y la suscripción `EN_PRUEBA`.
- **PLT-02** Verificación del email (enlace válido 24 h). Sin verificar puede configurar pero **no publicar** su página de reservas.
- **PLT-03** Asistente de configuración inicial (5 pasos, se puede saltar y retomar):
  1. Datos del consultorio (nombre, dirección, mapa, logo).
  2. Perfil profesional (foto, especialidad, matrícula, biografía corta).
  3. Servicios (con plantillas por especialidad: ej. odontología ofrece "Consulta y diagnóstico 30 min", "Limpieza 45 min", "Curación 40 min", "Endodoncia 90 min").
  4. Horario semanal.
  5. Publicar: muestra el enlace `prollajta.bo/r/{slug}` y botones "Copiar", "Compartir por WhatsApp", "Descargar QR para imprimir".
- **PLT-04** El `slug` se sugiere desde el nombre (`dr-juan-perez`), es único, editable una vez cada 30 días; los slugs anteriores redirigen 90 días.

### Suscripción y cobro
- **PLT-05** La organización ve su plan, uso del mes (citas, WhatsApp) y fecha de vencimiento en `Configuración → Plan`.
- **PLT-06** Pago de suscripción: QR (vía pasarela, confirmación automática por webhook) o transferencia/QR manual con subida de comprobante (confirmación manual del superadmin).
- **PLT-07** Avisos de vencimiento a los 7, 3 y 1 días, y el día del vencimiento (email + aviso en el panel).
- **PLT-08** Tras el vencimiento: 7 días de gracia con aviso permanente; luego baja automática a plan Gratis. Las funciones que excedan el plan se desactivan, **nunca se borran datos**. Las citas ya reservadas se mantienen. Si hay un pago con comprobante **en revisión**, la baja se pausa hasta que el superadmin lo resuelva, con un máximo de 72 h; a las 24 h se le envía una alerta. Si la clínica tiene más profesionales que los permitidos, el ADMIN elige durante la gracia cuáles siguen activos para reservas; si no elige, sigue el que tenga más citas futuras. Los demás conservan su agenda y atienden sus citas ya dadas, pero no reciben nuevas.
- **PLT-09** Límites: al llegar al 80 % del cupo (citas o WhatsApp) se avisa; al 100 %, en Gratis se cierran nuevas reservas online (el panel sigue funcionando); en WhatsApp se pasa a email automáticamente.
- **PLT-10** Cambio de plan inmediato al subir (cobro prorrateado); al bajar, aplica en la siguiente renovación. Al bajar se aplica la misma elección de profesionales de PLT-08.

### Administración de la plataforma
- **PLT-11** Panel de superadmin: lista de organizaciones con filtros (estado, plan, ciudad, especialidad), detalle, uso, pagos.
- **PLT-12** Acciones: confirmar/rechazar pago manual, extender prueba, cambiar plan, suspender (con motivo), reactivar.
- **PLT-13** "Entrar como" (impersonar) a una organización **solo en modo lectura**, con motivo obligatorio, registrado en auditoría y visible para el dueño de la organización. No permite ver notas clínicas.
- **PLT-14** Métricas globales: organizaciones activas, nuevas por semana, conversión prueba → pago, citas creadas, tasa de inasistencia promedio, WhatsApp enviados (costo).
- **PLT-15** Gestión de catálogos globales: especialidades, plantillas de servicios por especialidad, feriados nacionales de Bolivia y departamentales (ej. 14 de septiembre en Cochabamba), plantillas de mensajes base.
- **PLT-16** Avisos globales (banner en todos los paneles, ej. "Mantenimiento el domingo 02:00–03:00").

### Módulos por tipo de cliente
- **PLT-18** El mismo sistema sirve a clínicas médicas y odontológicas. Al registrarse se elige el `perfil` y se activan sus módulos (por ejemplo, odontograma en las odontológicas). Un módulo solo es visible si está activo en la organización **y** lo permite su plan. Desactivarlo lo oculta sin borrar sus datos.

### Cancelación
- **PLT-17** El dueño puede cancelar la cuenta: se mantiene acceso de solo lectura 90 días y puede exportar todo (pacientes CSV, citas CSV, fichas PDF). Luego los datos se archivan cifrados según el plazo de conservación clínico y se eliminan los datos de agenda. Durante esos 90 días el dueño puede reactivarla.

### Qué falta y dónde llega

| Requisito | Falta | Llega en |
|---|---|---|
| PLT-02 | Impedir publicar la página sin email verificado | M5 (hoy solo avisa) |
| PLT-03 | Paso 5: publicar. Los pasos 1 a 4 están hechos; el 1 se divide en dos pantallas (clínica y sede) | M5 |
| PLT-04 | Que la dirección anterior redirija (ya queda guardada) | M5 |
| PLT-06 | Confirmación automática por la pasarela QR | M7 (P-03) |
| PLT-08 | Si no elige, seguir con quien tenga más citas futuras (hoy, los más antiguos) | M4 |
| PLT-12 y `02` §7 | Que la suspensión bloquee reservas, citas y pacientes nuevos (hoy bloquea personal) | M3 a M5 |

**Reglas que se precisaron al construir:** el monto del pago lo pone el sistema según el plan. Con el plan al día solo se renueva el mismo; otro plan lo cambia el superadmin. Quien paga durante la prueba o antes de vencer no pierde los días que le quedan. Quien renueva en la gracia no la gana gratis: el nuevo periodo empieza cuando venció el anterior. Las 72 h de pausa se cuentan desde que debía bajar a Gratis.

## 5. Configuración de la organización

Tabla `configuracion_organizacion` (valores por defecto entre paréntesis). Cada valor puede sobrescribirse por profesional o servicio cuando tenga sentido.

| Grupo | Clave | Por defecto |
|---|---|---|
| Reservas | `reserva_online_activa` | true |
| | `anticipacion_minima_min` (no se puede reservar con menos de X minutos) | 120 |
| | `anticipacion_maxima_dias` (hasta cuántos días adelante) | 60 |
| | `intervalo_slots_min` (cada cuánto se ofrecen horarios) | 15 |
| | `requiere_aprobacion` (la cita queda PENDIENTE hasta que recepción acepte) | false |
| | `campos_obligatorios_paciente` | nombre, apellido, teléfono |
| | `pedir_documento` | false |
| | `respuesta_solicitud_horas` (plazo para aprobar una solicitud o verificar un pago; ver `06_AGENDA_CITAS` §3) | 24 |
| | `respuesta_minima_antes_horas` (la solicitud se resuelve como mínimo X horas antes de la cita) | 3 |
| Cancelación | `cancelacion_minima_horas` (el paciente puede cancelar/reprogramar online hasta X horas antes) | 12 |
| | `max_reprogramaciones` | 2 |
| Inasistencias | `bloqueo_tras_inasistencias` (n.º de inasistencias que exigen adelanto o bloquean reserva online) | 2 |
| | `accion_bloqueo` (EXIGIR_ADELANTO / BLOQUEAR_ONLINE) | EXIGIR_ADELANTO |
| Recordatorios | `recordatorios` (lista de offsets) | [24 h, 2 h] |
| | `canal_preferido` | WHATSAPP (si el plan lo permite), si no EMAIL |
| | `pedir_confirmacion` | true |
| Pagos | `adelanto_por_defecto` | ninguno |
| | `expiracion_retencion_min` (tiempo para pagar el adelanto; el horario se guarda 2 min más) | 15 |
| Apariencia | `mostrar_precios` | true |
| | `mensaje_bienvenida` | "" |
| Privacidad | `texto_politica_privacidad` | plantilla del sistema |
| Formato | `formato_hora` (H24 / H12) | H24 |

Se crean con el módulo que las usa. En M1 existen las de Reservas (menos `campos_obligatorios_paciente` y `pedir_documento`), Cancelación, Inasistencias y Formato; las demás llegan en M5 a M7.

## 6. Modalidades de venta

| Modalidad | Cómo funciona | Cuándo |
|---|---|---|
| **SaaS mensual** (principal) | Todos los clientes en la misma instalación y base de datos, aislados por `organizacion_id` | Desde el inicio |
| **Instancia dedicada** | Instalación completa para un solo cliente, con su propia base, administrada por nosotros | Cuando un cliente lo pida y pague la diferencia |
| **Sistema instalado** | La misma instalación en el servidor del cliente, con licencia y contrato de soporte | M8 |

- Las tres usan **el mismo código y las mismas imágenes**. Una instancia dedicada es una instalación con una sola organización.
- Lo personalizado se resuelve con configuración, marca, plantillas y módulos. **No se crean copias del código por cliente.**
- Un proceso no atiende a la vez la base compartida y bases dedicadas.
- El contrato de soporte exige actualizar al menos una vez al año.
- **PLT-19** Clave de licencia firmada (Ed25519) para el sistema instalado: cliente, módulos, número de profesionales y vencimiento. Se valida sin internet. Al vencer hay 30 días de gracia y luego el sistema queda en solo lectura; nunca se bloquea el acceso a las historias clínicas.

## 7. Criterios de aceptación clave

- Un médico nuevo puede registrarse y tener su página de reservas publicada en **menos de 10 minutos** usando el asistente y las plantillas.
- Una organización suspendida no puede recibir reservas online; su página pública muestra "Este consultorio no está recibiendo reservas en línea. Contacto: {teléfono}".
- **La suspensión no perjudica a los pacientes**: las citas ya dadas se mantienen, sus recordatorios salen, el paciente puede cancelar desde su enlace y el personal puede ver la agenda, atender y leer las fichas. Se bloquean las reservas online, las citas nuevas y las altas de pacientes y de personal.
- Un pago confirmado por webhook extiende la suscripción sin intervención manual y queda en auditoría.
