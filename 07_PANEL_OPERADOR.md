# 07 — Panel del operador

Pantallas que usan **recepción, profesionales y administradores** de la organización. Ruta base `/panel`.

Prefijo de requisitos: **OPE**.

---

## En breve

| | |
|---|---|
| **Qué resuelve** | Las pantallas de recepción, profesional y administrador |
| **Módulo de código** | Frontend `app/(panel)` y `reportes` |
| **Depende de** | La API de todos los módulos |
| **En el MVP (M0–M6)** | OPE-01 a 05, 08 (básico) y 09 a 12 |
| **Después** | Lista de espera, caja, PWA, recorrido guiado (OPE-06, 07, 13 a 16) |
| **Lo que no puede fallar** | Crear una cita en menos de 20 segundos |

---

## 1. Principios de diseño

1. **La agenda es la pantalla principal.** Al entrar, recepción y profesionales caen en "Hoy".
2. **Menos clics para lo frecuente**: crear cita, buscar paciente, marcar llegada, cobrar.
3. **Funciona en el celular del profesional** (consultar agenda, bloquear un horario, ver ficha) y en la computadora de recepción (trabajo intensivo con teclado).
4. **Se actualiza solo** (eventos en tiempo real, ver `06_AGENDA_CITAS` §9).
5. **Sencillo de aprender**: una recepcionista nueva debe poder agendar sin capacitación formal (la complejidad de otros sistemas es una queja frecuente en las reseñas).

## 2. Navegación

Barra lateral (escritorio) / barra inferior (celular):

| Ícono | Sección | Roles |
|---|---|---|
| 🏠 | **Hoy** | todos |
| 📅 | **Agenda** | todos |
| 👤 | **Pacientes** | todos |
| ⏳ | **Lista de espera / Por llamar** | recepción, admin |
| 💵 | **Caja** | recepción, admin, (profesional si se habilita) |
| 📊 | **Reportes** | admin, profesional (propios) |
| ⚙️ | **Configuración** | admin (profesional: su perfil y horario) |

Cabecera: selector de organización (si tiene varias) y sede, buscador global (`Ctrl+K`: pacientes, citas por código, acciones como "Nueva cita"), campana de notificaciones internas, menú de usuario.

## 3. Pantallas

### 3.1 Hoy (OPE-01)
- **Recepción**: línea de tiempo del día por profesional; tarjetas: "Por confirmar (5)", "En sala (2)", "Por marcar (1)", "Sin cerrar de ayer (1)", "Pagos pendientes (3)", "Reservas online nuevas desde ayer (4)".
- **Profesional**: lista de sus pacientes del día en orden (hora, nombre, servicio, primera vez, alergias, confirmó). Botón grande "Atender" en el siguiente paciente en sala. Resumen: "9 citas · 6 confirmadas · 1 en sala". Aviso "Notas sin firmar (2)" si quedaron borradores.
- Acción rápida para el profesional desde el celular: "Llego tarde 20 min" → avisa a los pacientes de las próximas citas por WhatsApp (M8).

### 3.2 Agenda (OPE-02)
- Vistas: **Día** (columnas por profesional o por recurso), **Semana** (un profesional), **Mes** (densidad), **Lista** (filtrable, exportable).
- Colores por servicio o por profesional (configurable); estados con íconos (ver AGE-21).
- Zonas grises = fuera de horario; rayado = bloqueos; feriados con banda superior.
- Interacciones:
  - Clic en hueco → crear cita (panel lateral).
  - Arrastrar cita → reprogramar (confirma y pregunta "¿Avisar al paciente?" — sí por defecto).
  - Estirar el borde inferior → cambiar duración.
  - Clic derecho / menú "⋯" en la cita → Confirmar, Llegó, Cancelar, No asistió, Cobrar, Ver ficha, Enviar mensaje, Copiar enlace de gestión.
  - Selección de rango → "Bloquear horario".
- Filtros: profesionales (multiselección), sede, servicio, estado.
- Imprimir / PDF de la agenda del día (muchos consultorios aún la imprimen).
- En celular: vista Día de un profesional, deslizar para cambiar de día.

### 3.3 Panel lateral de cita (OPE-03)
Contenido: paciente (con alertas), servicio, fecha/hora, profesional, estado e historial, origen, motivo escrito por el paciente, notas internas, pago (precio, adelanto, saldo, botón Cobrar), mensajes enviados (recordatorio entregado/leído/respondido), acciones.

### 3.4 Pacientes (OPE-04)
- Tabla con búsqueda instantánea, filtros (etiquetas, última visita, inasistencias, cumpleaños del mes), exportar CSV (permiso).
- Ficha con pestañas (ver `05_PACIENTES_FICHA` PAC-07).
- Botones: Nueva cita, Enviar WhatsApp (abre plantilla o `wa.me`), Fusionar.

### 3.5 Vista de atención del profesional (OPE-05)
Pantalla dividida: izquierda resumen (antecedentes, alergias, últimas notas, adjuntos recientes, odontograma en M8); derecha nota de la consulta actual con guardado automático. Botones: Terminar consulta, Agendar control (abre disponibilidad con servicio sugerido), Adjuntar archivo (desde celular abre la cámara para fotografiar una radiografía o receta).

### 3.6 Lista de espera y Por llamar (OPE-06)
- Lista de espera activa con filtros y botón "Ofrecer hueco" manual.
- "Por llamar": recalls vencidos, citas "por reprogramar" tras cancelación masiva, pacientes que no confirmaron la cita de mañana. Cada fila con botón WhatsApp y registro del resultado ("No contesta", "Agendado", "No le interesa").

### 3.7 Caja (OPE-07)
Ver `10_PAGOS_CAJA`: apertura, cobros del día, adelantos recibidos por QR, cierre con arqueo.

### 3.8 Reportes (OPE-08)
| Reporte | Contenido |
|---|---|
| Resumen del período | Citas por estado, % asistencia, % inasistencia, % cancelación, ingresos, ticket promedio |
| Ocupación | % de horas ocupadas vs. disponibles por profesional y día de la semana; horas pico |
| Origen de citas | Online vs. recepción vs. lista de espera vs. recall; reservas fuera de horario de atención (dato que muestra el valor de la reserva 24/7) |
| Inasistencias | Ranking de pacientes, por servicio, por día; efecto de los recordatorios (confirmó vs. no confirmó) |
| Pacientes | Nuevos vs. recurrentes, cómo nos conocieron |
| Ingresos | Por servicio, profesional, método de pago (ver `10_PAGOS_CAJA`) |
| Lista de espera | Huecos liberados vs. recuperados |
| Mensajes | Enviados, entregados, leídos, confirmaciones obtenidas, costo de WhatsApp |

Todos con filtro de fechas, profesional y sede; exportar a Excel.

### 3.9 Configuración (OPE-09)
Secciones: Organización (datos, logo, colores), Sedes, Recursos, Equipo e invitaciones, Profesionales, Servicios, Horarios y excepciones, Reglas de reserva (ver `02_PLATAFORMA` §5), Recordatorios y plantillas de mensajes, Pagos (QR, adelantos, política), Página pública (vista previa, enlace, QR imprimible, widget), Plan y facturación, Auditoría, Exportar datos.

## 4. Requisitos de usabilidad

- **OPE-10** Atajos de teclado (escritorio): `N` nueva cita, `/` o `Ctrl+K` buscar, `T` ir a hoy, `←/→` día anterior/siguiente, `D/S/M` vista día/semana/mes, `Esc` cerrar panel.
- **OPE-11** Deshacer: tras mover o cancelar una cita, aviso "Cita movida · Deshacer" durante **8 s**; el servidor lo acepta hasta los 15 s, por si la conexión es lenta. Todo lo que no se puede revertir **espera 15 s**: el mensaje al paciente, convertir el adelanto en crédito y ofrecer el hueco a la lista de espera. Mientras tanto, la reserva online tampoco ofrece ese horario. Si otra persona del personal lo ocupó, se avisa que ya no se puede deshacer.
- **OPE-12** Notificaciones internas en el panel (y push del navegador opcional): nueva reserva online, cancelación del paciente, paciente pidió reprogramar, pago QR recibido, respuesta de WhatsApp que el bot no entendió.
- **OPE-13** Modo oscuro opcional y tamaño de letra ajustable.
- **OPE-14** Instalable como **PWA** (ícono en el celular, abre a pantalla completa). Sin modo sin conexión completo en el MVP; si se pierde la conexión, se muestra aviso y se bloquean las acciones de escritura para evitar inconsistencias.
- **OPE-15** Recorrido guiado la primera vez (5 pasos) y ayuda contextual "?" en cada pantalla, con enlace a video corto.
- **OPE-16** Todas las tablas: orden por columna, paginación, estado vacío con acción sugerida, carga con esqueleto.

## 5. Componentes de UI reutilizables (`frontend/components/ui`)

`Calendario` (envoltorio de FullCalendar con estados), `BuscadorPaciente` (combobox con alta rápida), `SelectorHorario` (rejilla de slots), `TarjetaCita`, `BadgeEstadoCita`, `AlertasPaciente`, `SelectorFechaRango`, `MontoBs` (formato moneda), `TelefonoInput` (+591), `CampoDocumento` (CI + complemento + expedido), `EditorNota`, `VisorAdjunto`, `DialogoConfirmacion`, `EstadoVacio`.

## 6. Criterios de aceptación clave

- Una recepcionista crea una cita para un paciente existente en < 20 s y para uno nuevo en < 40 s (medido en prueba con usuarios reales).
- La agenda del día de un profesional con 20 citas carga en < 1 s.
- En un celular de 360 px, el profesional puede ver su día, abrir una cita, ver alergias y bloquear la tarde sin hacer zoom.
- Mover una cita por arrastre y deshacer dentro de 8 s deja todo como estaba y no envía mensaje al paciente.
