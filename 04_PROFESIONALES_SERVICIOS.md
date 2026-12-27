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
sede
  id, organizacion_id, nombre, direccion, referencia, ciudad, departamento (decide los feriados),
  latitud, longitud, telefono, whatsapp, zona_horaria, instrucciones_llegada, activa, version

profesional
  id, organizacion_id, usuario_id (null = no usa el sistema), nombre_publico, titulo,
  especialidades (códigos del catálogo de `02`), matricula, colegio, biografia (máx. 600), idiomas,
  foto_id, slug (único en la organización), color, visible_online, acepta_nuevos_pacientes,
  activo, preferente (PLT-08), version, horario_version

plantilla_servicio (global)
  id, especialidad, nombre, categoria, duracion_min, buffer_despues_min, modalidad, solo_pacientes_existentes

servicio
  id, organizacion_id, nombre (único entre los activos), descripcion, categoria, especialidad,
  duracion_min, buffer_antes_min, buffer_despues_min, precio_centavos (null = "a consultar"), mostrar_precio,
  modalidad (PRESENCIAL|VIRTUAL|AMBAS), visible_online, requiere_aprobacion (null = lo de la clínica),
  solo_pacientes_existentes, instrucciones_previas,
  nombre_sensible (en mensajes se muestra "consulta"), activo, version

servicio_profesional            -- quién lo presta y con qué ajustes (null = los del servicio)
  servicio_id, profesional_id, duracion_min, precio_centavos

horario                         -- semana que vale desde una fecha hasta que empiece la siguiente
  id, profesional_id, desde
horario_bloque
  id, horario_id, sede_id, dia (1=lunes..7), inicio, fin, modalidad, servicios (vacío = todos)

excepcion_horario               -- cambios puntuales
  id, profesional_id (null = todos), sede_id (null = todas), tipo (BLOQUEO|HORARIO_EXTRA),
  inicio, fin (timestamptz), motivo, creado_por

feriado (global)                -- cómo actualizarlo cada año: infra/runbooks/feriados.md
  id, fecha, nombre, departamento (null = nacional)
feriado_trabajado               -- los que esta clínica sí atiende
  organizacion_id, feriado_id
```

**Llega después:** recursos y `servicio_recurso` (M8), adelantos (M7), control periódico `recall_dias` (M8). **No se construyó** por no hacer falta: género del profesional, especialidades propias de cada clínica y bloqueos que se repiten cada año.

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
| GET | `/sedes`, `/profesionales`, `/profesionales/:id`, `/profesionales/:id/servicios`, `/servicios`, `/feriados?anio=` | cualquier miembro |
| POST, PUT | `/sedes`, `/sedes/:id`, y `/activar`, `/desactivar` | `configuracion.organizacion` |
| POST | `/profesionales`, `/profesionales/:id/activar`, `/desactivar` | `equipo.gestionar` |
| PUT | `/profesionales/preferentes` (PLT-08) | `equipo.gestionar` |
| PUT, DELETE | `/profesionales/:id`, `/profesionales/:id/foto` | `profesionales.editar` (propio o ADMIN) |
| POST, PUT | `/servicios`, `/servicios/desde-plantillas`, `/servicios/:id`, y `/activar`, `/desactivar` | `servicios.gestionar` |
| PUT | `/profesionales/:id/servicios` | `servicios.gestionar` |
| GET | `/profesionales/:id/horario-semanal`, `/excepciones`, `/disponibilidad-efectiva?desde=` (7 días) | `agenda.ver` |
| PUT, DELETE | `/profesionales/:id/horario-semanal`, `/horario-semanal/:desde` (descarta uno futuro) | `horarios.configurar` |
| POST, DELETE | `/profesionales/:id/excepciones` | `agenda.bloquear_horario` |
| GET, POST, DELETE | `/cierres` (para toda la clínica o una sede) | `configuracion.organizacion` |
| PUT | `/feriados/:id` (si se atiende) | `configuracion.organizacion` |
| GET | `/inicio` (qué pasos del asistente faltan) | `configuracion.organizacion` |

### Reglas que se precisaron al construir

- Un horario nuevo reemplaza al vigente desde su fecha; los que ya tenían una fecha posterior no cambian. Lo pasado no se edita.
- Un bloqueo gana siempre a un horario extra. En feriado no se puede agregar horario extra sin marcar antes que la clínica atiende.
- Un bloque empieza y termina el mismo día: no hay turnos que crucen la medianoche.
- No se puede cerrar una sede con horarios vigentes o futuros, ni la última.
- Desactivar conserva horario, servicios y perfil. Quitar el acceso a un usuario **no** desactiva su agenda.
- El motivo de una ausencia puede revelar un dato de salud: no se copia a la auditoría y la pantalla pide no escribirlo.
- El mapa carga imágenes de OpenStreetMap solo cuando alguien lo abre.

### Qué falta y dónde llega

| Requisito | Falta | Llega en |
|---|---|---|
| PRO-02, PRO-03, PRO-11, "Cómo llegar" | Página pública y filtros de la reserva | M5 |
| PRO-04, PRO-16, PRO-19 | Mostrar las citas afectadas y decidir qué hacer; eventos `HorarioCambiado` y `ProfesionalDesactivado` | M4 |
| PRO-08 | Bloquear en la agenda la preparación y la limpieza (hoy solo se guardan) | M4 |
| PRO-12 | Enviar las instrucciones en los mensajes | M6 |

## 8. Criterios de aceptación clave

- Un odontólogo puede configurar "Lun–Vie 09:00–13:00 y 15:00–19:00, Sáb 09:00–12:00" en menos de 2 minutos.
- Crear unas vacaciones del 2 al 15 de enero que se cruzan con 6 citas muestra esas 6 citas y permite avisar a todos con un clic.
- Un servicio de 45 min con 10 min de buffer posterior no permite reservar otra cita hasta 55 min después del inicio.
