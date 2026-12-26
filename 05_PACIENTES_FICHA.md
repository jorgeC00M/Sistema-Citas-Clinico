# 05 — Pacientes y ficha clínica

Registro de pacientes, ficha clínica básica y módulos por especialidad.

Prefijo de requisitos: **PAC**.

---

## En breve

| | |
|---|---|
| **Qué resuelve** | Datos del paciente, antecedentes, notas y archivos |
| **Módulo de código** | `pacientes` |
| **Depende de** | Plataforma, Profesionales |
| **En el MVP (M0–M6)** | PAC-01 a 13 y 15 (el adelanto por inasistencias, en M7) |
| **Después** | Plantillas, PDF, compartir ficha, controles periódicos, odontograma (PAC-14, 16 a 23) |
| **Lo que no puede fallar** | Una nota firmada no se modifica; las alergias graves siempre se ven |

---

## 1. Alcance por paso

| Paso | Contenido |
|---|---|
| M3 (MVP) | Registro de pacientes, deduplicación, menores con tutor, antecedentes básicos (alergias, medicamentos, enfermedades), nota por cita, historial de citas, adjuntos, consentimientos firmados, contador de inasistencias. |
| Lanzamiento | Exportación de la ficha en PDF, compartir ficha entre profesionales. |
| M8 | Controles periódicos (recall), odontograma y plan de tratamiento, plantillas de historia clínica por especialidad, recetas y certificados en PDF. |

> El objetivo **no** es reemplazar un sistema hospitalario completo, sino que el profesional tenga en la misma pantalla de la cita lo mínimo que necesita (antecedentes, alergias y lo que hizo la última vez).

## 2. Modelo de datos

```
paciente
  id, organizacion_id, codigo (P-000123),
  nombre, apellido_paterno, apellido_materno,
  tipo_documento, numero_documento, complemento, expedido,
  fecha_nacimiento, sexo (F|M|OTRO|NO_INDICA),
  telefono (E.164), telefono_verificado_en, email,
  direccion, ciudad, ocupacion,
  seguro (texto libre: "Particular", "CNS", "Seguro privado X"), numero_asegurado,
  contacto_emergencia_nombre, contacto_emergencia_telefono,
  tutor_id (paciente o contacto responsable si es menor), parentesco_tutor,
  canal_preferido (WHATSAPP|EMAIL|SMS), acepta_recordatorios, acepta_promociones,
  origen (ONLINE|RECEPCION|IMPORTACION), como_nos_conocio,
  inasistencias_total, inasistencias_12m, inasistencias_perdonadas_hasta (timestamptz),
  bloqueado_online (bool), motivo_bloqueo,
  notas_administrativas (no clínicas), etiquetas (text[]),
  version, creado_en, eliminado_en
  índices: (organizacion_id, telefono), (organizacion_id, numero_documento), trigram sobre nombre completo

antecedente                     -- ficha clínica base (cifrado TRV-09)
  id, paciente_id, tipo (ALERGIA|MEDICAMENTO|ENFERMEDAD|CIRUGIA|FAMILIAR|HABITO|OTRO),
  descripcion, severidad (para alergias: LEVE|MODERADA|GRAVE), activo, registrado_por, fecha

nota_clinica                    -- evolución, una o más por cita (cifrado)
  id, paciente_id, cita_id (nullable), profesional_id, plantilla_id,
  motivo_consulta, contenido (texto enriquecido / jsonb según plantilla),
  diagnostico_texto, diagnostico_cie10 (opcional), plan_tratamiento,
  firmada_en (después de firmar no se edita; solo adendas), adenda_de (nota_id), creado_en

adjunto
  id, paciente_id, cita_id, tipo (CLINICO|ADMINISTRATIVO), categoria (RADIOGRAFIA|LABORATORIO|
  RECETA|ORDEN|CONSENTIMIENTO|COMPROBANTE|OTRO), nombre, mime, tamano, s3_key, cifrado, subido_por

consentimiento_paciente
  id, paciente_id, tipo (PRIVACIDAD|RECORDATORIOS|PROMOCIONES|TRATAMIENTO), version_texto,
  aceptado_en, ip, medio (ONLINE|FIRMA_PAPEL_ESCANEADA|FIRMA_DIGITAL_TABLET), adjunto_id

acceso_compartido_ficha
  paciente_id, profesional_origen_id, profesional_destino_id, motivo, desde, hasta

recall                          -- M8
  id, paciente_id, servicio_id, profesional_id, fecha_sugerida, estado (PENDIENTE|AVISADO|AGENDADO|DESCARTADO)

-- M8 odontología
odontograma
  id, paciente_id, tipo (PERMANENTE|TEMPORAL|MIXTO), fecha, profesional_id, version
odontograma_pieza
  odontograma_id, pieza (FDI: 11..48, 51..85), cara (O|M|D|V|L/P|null = pieza completa),
  estado (SANO|CARIES|OBTURADO|AUSENTE|CORONA|ENDODONCIA|EXTRACCION_INDICADA|IMPLANTE|...),
  es_hallazgo (rojo) / es_tratamiento_realizado (azul), nota
plan_tratamiento
  id, paciente_id, profesional_id, estado (PROPUESTO|ACEPTADO|EN_CURSO|TERMINADO|ABANDONADO),
  total_centavos
plan_tratamiento_item
  plan_id, servicio_id, pieza, cara, precio_centavos, estado (PENDIENTE|AGENDADO|REALIZADO), cita_id
```

## 3. Requisitos — Registro de pacientes

- **PAC-01** Alta rápida desde la agenda (solo nombre, apellido y teléfono) y alta completa desde el módulo Pacientes.
- **PAC-02** Búsqueda instantánea (mientras escribe) por nombre, apellido, teléfono, CI o código; tolera acentos y orden de palabras ("perez juan" encuentra "Juan Pérez").
- **PAC-03** Deduplicación:
  - Al crear: si coincide teléfono **o** documento con un paciente existente, se muestra "¿Es este paciente?" antes de crear uno nuevo.
  - En reservas online: se identifica al paciente por **teléfono verificado + nombre similar**. Si el teléfono existe pero el nombre es muy distinto (ej. la madre reserva para el hijo), se crea un paciente nuevo vinculado al mismo teléfono (ver PAC-05).
  - Herramienta de **fusión** de duplicados (`pacientes.fusionar_duplicados`): elige el registro principal, mueve notas y adjuntos, y emite `PacientesFusionados` para que Agenda, Pagos y Notificaciones actualicen los suyos; registra en auditoría.
- **PAC-04** Un mismo teléfono puede pertenecer a varios pacientes (familia). En la reserva online, tras verificar el teléfono, se muestra "¿Para quién es la cita?" con los pacientes asociados + "Otra persona".
- **PAC-05** Menores de edad (< 18 años según fecha de nacimiento): se registra tutor/responsable; los mensajes se envían al teléfono del tutor.
- **PAC-06** Importación desde Excel/CSV (plantilla descargable) para profesionales que ya tienen una lista de pacientes. Muestra vista previa, errores por fila y duplicados antes de confirmar.
- **PAC-07** Ficha del paciente — pestañas:
  - El frontend arma la ficha llamando a cada módulo (Pacientes, Agenda, Pagos, Notificaciones).
  1. **Resumen**: datos, alertas visibles (alergias graves en rojo, deuda pendiente, inasistencias), próximas citas.
  2. **Citas**: historial completo con estado, servicio, profesional, pago.
  3. **Clínica** (solo con permiso): antecedentes, notas por fecha, odontograma (M8).
  4. **Archivos**: adjuntos con vista previa.
  5. **Pagos**: cobros, adelantos y saldo (ver `10_PAGOS_CAJA`).
  6. **Mensajes**: historial de notificaciones enviadas y respuestas (ver `09_NOTIFICACIONES`).

## 4. Requisitos — Inasistencias

- **PAC-08** Agenda informa a Pacientes el resultado de cada cita (`registrarAsistencia`) y Pacientes actualiza `inasistencias_total` e `inasistencias_12m` (recalculado cada noche). Si una inasistencia se corrige, también se descuenta. Pacientes no consulta la agenda. `inasistencias_12m` cuenta las de los últimos 12 meses **posteriores** a `inasistencias_perdonadas_hasta`, y es la que se compara con el umbral. `inasistencias_total` es solo informativa.
- **PAC-09** Al llegar al umbral configurado (`bloqueo_tras_inasistencias`), según la configuración:
  - `EXIGIR_ADELANTO`: en adelante, sus reservas online requieren adelanto aunque el servicio no lo pida. Si la clínica no puede cobrar online (antes de M7, plan Gratis o sin método configurado), la reserva queda `PENDIENTE` de aprobación en lugar de exigir el adelanto.
  - `BLOQUEAR_ONLINE`: no puede reservar online; ve el mensaje "Para agendar comunícate al {teléfono}".
- **PAC-10** El personal ve un indicador en la cita y en la ficha ("2 inasistencias") y puede quitar el bloqueo manualmente con motivo. Al quitarlo se guarda la fecha en `inasistencias_perdonadas_hasta`: el recálculo nocturno no vuelve a bloquearlo por las faltas anteriores.

## 5. Requisitos — Ficha clínica

- **PAC-11** Antecedentes estructurados; alergias con severidad. Las alergias activas se muestran **siempre** en la cabecera de la ficha y en el detalle de la cita del profesional.
- **PAC-12** Nota clínica por cita, desde la vista de la cita ("Atender"): motivo, evolución, diagnóstico (texto libre; CIE-10 opcional con buscador), plan. Guardado automático cada 10 s como borrador.
- **PAC-13** Firma de la nota: **solo por acción del profesional**, al pulsar "Terminar" (avisa que la nota se firmará) o "Firmar". El cierre automático de una cita (AGE-20) nunca firma: la nota queda en borrador y aparece en "Notas sin firmar" del profesional. Después de firmada no se edita, solo se agregan **adendas** con fecha y autor (requisito de integridad del expediente).
- **PAC-14** Plantillas de nota por especialidad (M8): medicina general (SOAP), psicología (sesión), nutrición (medidas: peso, talla, IMC calculado, perímetro abdominal con gráfico de evolución), odontología (procedimiento por pieza).
- **PAC-15** Adjuntos clínicos (radiografías, laboratorios) cifrados; vista previa de imágenes y PDF dentro del sistema.
- **PAC-16** Exportar ficha a PDF con membrete de la organización (para el lanzamiento) — audita la exportación.
- **PAC-17** Compartir ficha con otro profesional de la organización por tiempo limitado (ej. interconsulta), con motivo.

## 6. Recall — controles periódicos (M8)

- **PAC-18** Cuando Agenda informa que se atendió (`ATENDIDA`) una cita de un servicio con recall configurado (ej. limpieza → 6 meses; ortodoncia → 30 días), se crea un `recall` con fecha sugerida.
- **PAC-19** 7 días antes de la fecha sugerida, el sistema envía (si el paciente aceptó recordatorios) "Te toca tu control de limpieza con la Dra. Rojas. Reserva aquí: {enlace}" con el servicio preseleccionado.
- **PAC-20** Lista de "Pacientes por llamar" para recepción: recalls vencidos sin reserva, ordenados por antigüedad.

## 7. Odontograma (M8)

- **PAC-21** Odontograma interactivo con numeración FDI (adulto, niño y mixto). Clic en pieza → seleccionar cara(s) → estado. Convención de colores: **rojo** = hallazgo/por hacer, **azul** = tratamiento realizado.
- **PAC-22** Historial de versiones del odontograma por fecha (no se sobreescribe; se crea una versión en cada consulta).
- **PAC-23** Desde los hallazgos se genera un **plan de tratamiento** con precios del catálogo de servicios → presupuesto en PDF → al aceptarlo, cada ítem se puede agendar en una cita.

## 8. Endpoints principales

| Método | Ruta | Permiso |
|---|---|---|
| GET | `/pacientes?q=` | `pacientes.ver_datos` |
| POST/PATCH | `/pacientes`, `/pacientes/:id` | `pacientes.editar_datos` |
| POST | `/pacientes/:id/fusionar` | `pacientes.fusionar_duplicados` |
| POST | `/pacientes/importar` (multipart) | `pacientes.editar_datos` |
| GET/POST | `/pacientes/:id/antecedentes` | `ficha_clinica.*` |
| GET/POST | `/pacientes/:id/notas`, `POST /notas/:id/firmar`, `POST /notas/:id/adendas` | `ficha_clinica.*` |
| GET/POST | `/pacientes/:id/adjuntos`, `GET /adjuntos/:id/url` | según tipo |
| GET | `/pacientes/:id/exportar.pdf` | `exportar.datos` |

## 9. Criterios de aceptación clave

- Buscar "rojas 7123" encuentra a la paciente Rojas cuyo teléfono contiene 7123 en < 200 ms con 20.000 pacientes.
- Una nota firmada no puede modificarse por la API (409) y su adenda queda vinculada y visible debajo.
- Una cita cerrada automáticamente deja su nota en borrador, visible en "Notas sin firmar".
- Quitar el bloqueo a un paciente con 2 inasistencias sigue vigente después del recálculo nocturno.
- Una madre que reserva para su hijo con su mismo teléfono no sobreescribe los datos de su propia ficha.
- Cada lectura de la pestaña Clínica genera un registro en auditoría.
