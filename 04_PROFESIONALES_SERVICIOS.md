# 04 — Profesionales, servicios y horarios

Define **quién atiende, qué ofrece, dónde y cuándo**. Es la base del motor de disponibilidad (`06_AGENDA_CITAS`).

Prefijo de requisitos: **PRO**.

---

## En breve

| | |
|---|---|
| **Qué resuelve** | Quién atiende, qué servicios ofrece, dónde y en qué horario |
| **Módulo de código** | `profesionales` |
| **Depende de** | Plataforma |
| **En el MVP (M0–M6)** | PRO-01 a 05, 07 a 09 y 11 a 19 |
| **Después** | Recursos como sillones y salas, adelantos (PRO-06, 10) |
| **Lo que no puede fallar** | Los feriados y las vacaciones bloquean la agenda |

---

## 1. Modelo de datos

```
especialidad (global, ampliable por organización)
  id, nombre (Medicina general, Odontología, Ortodoncia, Pediatría, Ginecología, Psicología,
  Nutrición, Fisioterapia, Dermatología, Cardiología, Oftalmología, ...), slug, icono,
  organizacion_id (null = global)

profesional
  id, organizacion_id, nombre_publico ("Dra. Ana Rojas"), titulo (Dr./Dra./Lic./Od.),
  especialidades (ids), matricula_profesional, colegio (ej. Colegio Médico de Cochabamba),
  foto_url, biografia (máx. 600 car.), idiomas, genero (opcional, para filtros),
  color_agenda, slug (único en la organización), visible_online, acepta_nuevos_pacientes,
  orden, activo

sede
  id, organizacion_id, nombre, direccion, referencia ("frente a la plaza…"), ciudad,
  latitud, longitud, telefono, whatsapp, zona_horaria, instrucciones_llegada, activa

recurso                         -- plan Clínica
  id, organizacion_id, sede_id, nombre ("Consultorio 2", "Sillón dental 1", "Ecógrafo"),
  tipo (SALA|SILLON|EQUIPO), capacidad (default 1), activo

servicio
  id, organizacion_id, nombre, descripcion_publica, categoria, especialidad_id,
  duracion_min, buffer_antes_min, buffer_despues_min,
  precio_centavos (null = "a consultar"), mostrar_precio,
  modalidad (PRESENCIAL|VIRTUAL|AMBAS),
  adelanto_tipo (NINGUNO|MONTO|PORCENTAJE|TOTAL), adelanto_valor,
  visible_online, requiere_aprobacion (override), solo_pacientes_existentes,
  instrucciones_previas ("Venir en ayunas 8 h"), nombre_sensible (bool: en mensajes se muestra "consulta"),
  recall_dias (null = sin control periódico), color, activo, orden

servicio_profesional            -- quién presta el servicio y con qué ajustes
  servicio_id, profesional_id, duracion_min (override), precio_centavos (override), activo

servicio_recurso                -- qué recursos necesita
  servicio_id, tipo_recurso o recurso_id, cantidad

horario_semanal                 -- plantilla recurrente
  id, profesional_id, sede_id, dia_semana (1=lunes..7), hora_inicio, hora_fin,
  servicios_permitidos (null = todos), modalidad (PRESENCIAL|VIRTUAL|AMBAS),
  vigente_desde, vigente_hasta (null = indefinido)

excepcion_horario               -- cambios puntuales
  id, profesional_id (null = toda la sede/organización), sede_id, tipo (BLOQUEO|HORARIO_EXTRA),
  inicio (timestamptz), fin, motivo ("Vacaciones", "Congreso"), recurrente_anual, creado_por

feriado (global + por organización)
  id, fecha, nombre, alcance (NACIONAL|DEPARTAMENTAL), departamento, organizacion_id (null = global)
  organizacion_feriado_politica: TRABAJA|NO_TRABAJA por feriado (default NO_TRABAJA)
```

## 2. Requisitos — Profesionales

- **PRO-01** CRUD de profesionales (permiso `equipo.gestionar`). Un profesional puede existir **sin usuario** (la recepción le maneja la agenda) y vincularse luego a un usuario por invitación.
- **PRO-02** Perfil público: foto, nombre con título, especialidades, matrícula, biografía, idiomas, sedes donde atiende, servicios con precio (si `mostrar_precio`), próximos horarios libres.
- **PRO-03** `acepta_nuevos_pacientes = false` → en la reserva online solo pueden reservar pacientes que ya tienen ficha (validados por teléfono).
- **PRO-04** Desactivar un profesional con citas futuras obliga a elegir: reasignarlas a otro profesional, cancelarlas con aviso automático a los pacientes, o mantenerlas (deja de aparecer online).

## 3. Requisitos — Sedes y recursos

- **PRO-05** CRUD de sedes con ubicación en mapa (Leaflet + OpenStreetMap, sin costo de Google Maps). La página pública muestra botón "Cómo llegar" (enlace a Google Maps / Waze con coordenadas).
- **PRO-06** Recursos (plan Clínica): un servicio puede requerir un recurso (ej. "Limpieza dental" requiere 1 `SILLON`). La disponibilidad considera que el recurso esté libre. Si la organización no usa recursos, se ignoran.

## 4. Requisitos — Servicios

- **PRO-07** CRUD de servicios con plantillas por especialidad (cargadas por el superadmin). Ejemplos:

| Especialidad | Servicio | Duración | Notas |
|---|---|---|---|
| Medicina general | Consulta general | 20 min | |
| | Control / revisión de resultados | 15 min | `solo_pacientes_existentes` |
| Odontología | Consulta y diagnóstico | 30 min | |
| | Limpieza (profilaxis) | 45 min | recall 6 meses |
| | Curación / restauración | 40 min | |
| | Endodoncia | 90 min | adelanto sugerido |
| | Extracción simple | 30 min | |
| | Control de ortodoncia | 20 min | recall 30 días |
| Psicología | Sesión individual | 50 min (+10 buffer) | modalidad AMBAS |
| Nutrición | Primera consulta | 45 min | |
| | Control | 30 min | |
| Fisioterapia | Sesión | 45 min | paquetes de sesiones (M8) |

- **PRO-08** Duración efectiva ocupada en agenda = `buffer_antes + duracion + buffer_despues`. Al paciente solo se le muestra la hora de inicio y la duración del servicio.
- **PRO-09** Precio y duración pueden variar por profesional (`servicio_profesional`). Ej.: la consulta del especialista cuesta más que la del general.
- **PRO-10** Servicio con adelanto: se define monto fijo, porcentaje del precio o pago total. Requiere plan con `PAGOS_QR` (ver `10_PAGOS_CAJA`).
- **PRO-11** `visible_online = false`: el servicio solo puede agendarlo el personal (ej. cirugías que requieren evaluación previa).
- **PRO-12** `instrucciones_previas` se incluyen en el mensaje de confirmación y en el recordatorio de 24 h.

## 5. Requisitos — Horarios

- **PRO-13** Editor de horario semanal visual por profesional y sede: varios bloques por día (ej. lunes 08:00–12:00 y 15:00–19:00), copiar un día a otros, plantilla "Lunes a viernes".
- **PRO-14** Un bloque puede limitarse a ciertos servicios (ej. "martes en la tarde solo ortodoncia") o a modalidad virtual.
- **PRO-15** Validación: un profesional **no** puede tener bloques solapados en dos sedes distintas (no puede estar en dos lugares a la vez). Debe haber al menos 30 min entre bloques de sedes distintas (configurable) para el traslado.
- **PRO-16** Excepciones:
  - **Bloqueo** (vacaciones, congreso, almuerzo extendido): por rango de fecha y hora, para un profesional o toda la sede.
  - **Horario extra** (atiende un sábado puntual).
  - Al crear un bloqueo que se cruza con citas existentes, el sistema muestra cuáles son y ofrece: cancelar y avisar, reprogramar (envía al paciente enlace para elegir nueva hora) o dejarlas.
- **PRO-17** Feriados: catálogo nacional de Bolivia precargado cada año (Año Nuevo, Estado Plurinacional 22/01, Carnaval, Viernes Santo, 1 de mayo, Corpus Christi, Año Nuevo Andino 21/06, 6 de agosto, Todos Santos 02/11, Navidad) y departamentales (Cochabamba 14/09, La Paz 16/07, Santa Cruz 24/09, etc.). Por defecto **no se atiende** en feriados; cada organización puede marcar que sí atiende.
- **PRO-18** Cambios de horario con `vigente_desde` futuro: permite publicar el nuevo horario desde una fecha sin afectar citas ya tomadas.
- **PRO-19** Al acortar un horario que deja citas fuera, se aplica el mismo flujo de PRO-16.
- **Citas afectadas** (PRO-04, PRO-16 y PRO-19): Profesionales no conoce las citas. El panel consulta antes a Agenda (`GET /agenda/conflictos`). Al guardar, Profesionales emite `HorarioCambiado` o `ProfesionalDesactivado`, y Agenda aplica lo elegido y marca como "por reprogramar" cualquier cita que haya entrado mientras tanto.

## 6. Vista "Disponibilidad efectiva"

Pantalla de solo lectura que muestra, para un profesional y una semana, el resultado final: horario semanal − excepciones − feriados + extras. Sirve para que el profesional verifique que lo que ven los pacientes es correcto antes de publicar.

## 7. Endpoints principales

| Método | Ruta | Permiso |
|---|---|---|
| GET/POST | `/profesionales` | `equipo.gestionar` (POST) |
| GET/PATCH | `/profesionales/:id` | propio o `equipo.gestionar` |
| GET/POST/PATCH | `/sedes`, `/recursos` | `configuracion.organizacion` |
| GET/POST/PATCH | `/servicios` | `servicios.gestionar` |
| PUT | `/profesionales/:id/servicios` | `servicios.gestionar` |
| GET/PUT | `/profesionales/:id/horario-semanal` | `horarios.configurar` |
| GET/POST/DELETE | `/profesionales/:id/excepciones` | `agenda.bloquear_horario` |
| GET | `/profesionales/:id/disponibilidad-efectiva?semana=2026-W52` | `agenda.ver` |
| GET | `/feriados?anio=2027` | autenticado |

## 8. Criterios de aceptación clave

- Un odontólogo puede configurar "Lun–Vie 09:00–13:00 y 15:00–19:00, Sáb 09:00–12:00" en menos de 2 minutos.
- Crear unas vacaciones del 2 al 15 de enero que se cruzan con 6 citas muestra esas 6 citas y permite avisar a todos con un clic.
- Un servicio de 45 min con 10 min de buffer posterior no permite reservar otra cita hasta 55 min después del inicio.
