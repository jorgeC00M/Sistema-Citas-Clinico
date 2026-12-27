# 15 — Pruebas y calidad

Cómo probar cada módulo por separado, qué casos no pueden fallar y cómo buscar, reportar y cerrar bugs a mano.

> **En breve:** para programar, §2 y §4; para probar a mano, §5 y §6; para publicar, §7.
>
> **Estado actual:** existen las pruebas de M0, M1 y M2. De CP-DIS-05 está probado que vacaciones y feriados quitan las horas; con la agenda se completa en M4. De CP-PLA-02 está probado lo que ya existe (la suspensión no permite agregar personal y no toca lo demás); se completa en M4 y M5. Cómo ejecutarlas está en `docs/desarrollo.md` §3.

---

## 1. Tipos de prueba

| Tipo | Qué comprueba | Herramienta | Cuándo corre |
|---|---|---|---|
| Unitaria | Una regla de negocio, sin base de datos | JUnit 5, jqwik | En cada cambio |
| De módulo | Un módulo completo, con los demás simulados | `@ApplicationModuleTest`, Testcontainers | En cada cambio |
| De límites | Que ningún módulo use a otro indebidamente | `ApplicationModules.verify()`, ArchUnit | En cada cambio |
| De API | Endpoints, permisos y aislamiento entre clínicas | Spring Boot Test, Testcontainers | En cada cambio |
| De interfaz | Componentes y formularios | Vitest | En cada cambio |
| E2E | Recorridos completos en el navegador | Playwright | Antes de cada versión (`11` §4) |
| Carga y fallas | Rendimiento y recuperación | k6, Testcontainers | Antes del piloto y del lanzamiento (ROB-19, ROB-20) |
| **Manual** | Lo que las automáticas no ven | Una persona, con §5 y §6 | Al cerrar cada módulo |

---

## 2. Cómo se comunican los módulos

Las dependencias permitidas están en `00_ARQUITECTURA_DOCKER` §3. Hay dos formas de comunicarse:
- **Llamada directa** hacia un módulo de nivel inferior.
- **Evento**, para avisar a módulos de nivel superior, que el emisor no conoce.

### Llamadas principales

| Quién llama | A quién | Para qué |
|---|---|---|
| `agenda` | `profesionales` | Horarios, excepciones, servicios y duración |
| `agenda` | `pacientes` | `consultarRestriccion` (¿bloqueado?, ¿exige adelanto?), `registrarAsistencia` (atendida o faltó) |
| `agenda` | `pagos` | `crearCobro`, `resolverAdelanto` al cancelar o corregir una inasistencia, `transferirAdelanto` al reprogramar, `puedeCobrarOnline` |
| `reservapublica` | `agenda` | Retener, confirmar, reprogramar y cancelar |
| `reservapublica` | `plataforma` | Datos públicos de la clínica y si está suspendida |
| `notificaciones` | `agenda` | Aplicar la respuesta del paciente (confirmo, cancelar) |
| `identidad`, `notificaciones` | `mensajeria` | Enviar WhatsApp o email |
| `pagos`, `plataforma` | `pasarela` | Crear y consultar un QR |

### Eventos

| Evento | Lo emite | Lo escuchan |
|---|---|---|
| `OrganizacionSuspendida`, `PlanCambiado` | `plataforma` | `notificaciones` |
| `HorarioCambiado`, `ProfesionalDesactivado` | `profesionales` | `agenda` |
| `PacientesFusionados` | `pacientes` | `agenda`, `pagos`, `notificaciones` |
| `ControlSugerido` | `pacientes` | `notificaciones` |
| `PagoPasarelaConfirmado` | `pasarela` | `pagos`, `plataforma` |
| `PagoConfirmado`, `PagoAnulado`, `CobroVencido` | `pagos` | `agenda`, `notificaciones` |
| `CitaConfirmada`, `CitaPendiente`, `CitaReprogramada`, `CitaCancelada`, `CitaAtendida`, `CitaNoAsistida` | `agenda` | `notificaciones` |
| `HorarioLiberado` | `agenda` | `agenda` (lista de espera) |
| `OfertaListaEspera` | `agenda` | `notificaciones` |

Cada evento lleva `eventoId`, `organizacionId` e identificadores; nunca datos clínicos, teléfonos ni códigos OTP. El OTP se envía directamente por `mensajeria` y no se guarda en el registro de eventos.

### Cómo probar cada módulo por separado

| Módulo | Qué se simula | Qué se comprueba |
|---|---|---|
| `plataforma` | `pasarela`, `mensajeria` | Alta, límites del plan, vencimientos |
| `identidad` | `mensajeria` | Login, roles, bloqueo, OTP |
| `profesionales` | Nada | Horarios, solapamientos, feriados |
| `pacientes` | Nada | Búsqueda, duplicados, notas firmadas, inasistencias |
| `agenda` | `pacientes` y `pagos` | Disponibilidad, estados, doble reserva |
| `pagos` | `pasarela` | Adelantos, créditos, caja |
| `notificaciones` | `mensajeria` y los eventos de entrada | Horas de envío, textos, respuestas |
| `reservapublica` | Se prueba con los módulos reales | Recorrido del paciente |

---

## 3. Datos de prueba

Se cargan con un comando en desarrollo y staging. Todo es ficticio. Los teléfonos y emails solo funcionan porque los envíos están simulados.

**Reloj fijo de las pruebas:** lunes 08/03/2027, 08:00, hora de Bolivia.

| Dato | Clínica A: "Dental Sonrisas" | Clínica B: "Consultorio Dr. López" |
|---|---|---|
| Perfil | Odontológico, plan Clínica | Médico, plan Profesional |
| Profesionales | Dra. Ana Rojas, Dr. Luis Vargas | Dr. Mario López |
| Recepción | Carla (solo la agenda de la Dra. Rojas) | Sin recepción |
| Administrador | Pedro (no es profesional) | El propio Dr. López |
| Horario | Lun–Vie 09:00–13:00 y 15:00–19:00 | Lun–Vie 14:00–18:00 |

**Servicios de la clínica A:** Limpieza (45 min + 10 min de buffer posterior), Endodoncia (90 min, con adelanto), Consulta (30 min, requiere aprobación).

**Casos especiales incluidos:**
- El Dr. Vargas también atiende en la clínica B, con el mismo usuario.
- María Pérez es paciente de las dos clínicas, con el mismo teléfono y fichas distintas.
- Una madre y su hijo menor comparten teléfono.
- Un paciente con 2 inasistencias y otro con alergia grave.
- Dos fichas duplicadas ("José Pérez" y "Jose Perez").
- Viernes 26/03/2027, feriado (Viernes Santo).
- Vacaciones de la Dra. Rojas del 15 al 19/03/2027.

---

## 4. Casos de prueba esenciales

Prioridad **1**: si falla, no se publica la versión. Prioridad **2**: se puede publicar solo si hay una alternativa conocida. Los casos marcados con (M) se hacen también a mano.

### 4.1 Aislamiento entre clínicas

| ID | Pasos | Resultado esperado | Requisito | Prior. |
|---|---|---|---|:-:|
| CP-AIS-01 (M) | Pedro (A) abre la dirección de un paciente de B | "No encontrado", sin revelar que existe | TRV-02 | 1 |
| CP-AIS-02 | Por cada endpoint, pedir desde A un registro de B | 404 en todos | TRV-02 | 1 |
| CP-AIS-03 | Consultar la base sin organización definida | 0 filas | ROB-03 | 1 |
| CP-AIS-04 | 200 peticiones simultáneas mezcladas de A y B | Ninguna respuesta con datos de la otra | ROB-03 | 1 |
| CP-AIS-05 | Una tarea envía recordatorios de A y luego de B | Cada mensaje con los datos de su clínica | ROB-03 | 1 |
| CP-AIS-06 (M) | El Dr. Vargas cambia de la clínica A a la B | Ve solo lo de la clínica elegida | USR-03 | 1 |
| CP-AIS-07 (M) | Buscar a María Pérez en A y en B | Dos fichas independientes, sin datos cruzados | TRV-01 | 1 |

### 4.2 Permisos

| ID | Pasos | Resultado esperado | Requisito | Prior. |
|---|---|---|---|:-:|
| CP-PER-01 (M) | Carla busca citas del Dr. Vargas | No aparecen; por API, 404 | USR-14 | 1 |
| CP-PER-02 (M) | Pedro abre la pestaña Clínica de un paciente | "Solo visible para el profesional tratante" | TRV-13 | 1 |
| CP-PER-03 | Rol × endpoint, según la matriz de permisos | Coincide con `03_USUARIOS_PERMISOS` §5 | USR-14 | 1 |
| CP-PER-04 | Suspender a Carla con la sesión abierta | Su siguiente acción es rechazada | USR-13 | 1 |
| CP-PER-05 | Renovar la sesión desde dos pestañas a la vez | Ambas siguen abiertas; el mismo token reutilizado 1 min después cierra todo | USR-02 | 1 |

### 4.2 bis Plataforma

| ID | Pasos | Resultado esperado | Requisito | Prior. |
|---|---|---|---|:-:|
| CP-PLA-01 | Terminan los 7 días de gracia con un comprobante en revisión | No baja a Gratis; hay alerta al superadmin | PLT-08 | 1 |
| CP-PLA-02 (M) | Suspender la clínica A con citas ya dadas | No acepta reservas nuevas; las citas y la lectura de fichas siguen | `02` §7 | 1 |
| CP-PLA-03 | Suspender y reactivar durante la prueba | La suscripción sigue `EN_PRUEBA` con la misma fecha | `02` §2 | 2 |

### 4.3 Disponibilidad

| ID | Pasos | Resultado esperado | Requisito | Prior. |
|---|---|---|---|:-:|
| CP-DIS-01 (M) | Dra. Rojas, martes 09/03, Limpieza, sin citas | Primer horario 09:00; el último de la mañana, 12:00 | AGE-01 | 1 |
| CP-DIS-02 (M) | Igual, con una Limpieza a las 09:00 | El siguiente es 10:00, nunca 09:45 | PRO-08 | 1 |
| CP-DIS-03 | Endodoncia, martes 09/03, sin citas | El último de la mañana es 11:30 | AGE-01 | 1 |
| CP-DIS-04 | Hoy lunes a las 08:00, con anticipación mínima de 2 h | El primer horario de hoy es 10:00 | AGE-01 | 1 |
| CP-DIS-05 (M) | Mirar del 15 al 19/03 y el 26/03 | Sin horarios de la Dra. Rojas | PRO-16, PRO-17 | 1 |
| CP-DIS-06 | Miles de agendas generadas al azar | Nunca se ofrece un horario ocupado o fuera de turno | ROB-18 | 1 |

### 4.4 Citas y estados

| ID | Pasos | Resultado esperado | Requisito | Prior. |
|---|---|---|---|:-:|
| CP-CIT-01 | 50 reservas simultáneas del mismo horario | 1 aceptada y 49 rechazadas con 409 | AGE-01 | 1 |
| CP-CIT-02 | Probar todos los pares de estados posibles | Solo pasan los de la tabla de `06_AGENDA_CITAS` §3 | AGE-06 | 1 |
| CP-CIT-03 (M) | Rechazar una solicitud pendiente | `CANCELADA`, horario libre y aviso al paciente | RES-10 | 1 |
| CP-CIT-04 (M) | Mover una cita solo 15 min | Se mueve sin chocar consigo misma | AGE-14 | 1 |
| CP-CIT-05 (M) | Mover una cita y pulsar Deshacer | Todo queda como antes y el paciente no recibe nada | OPE-11 | 2 |
| CP-CIT-06 | Dejar una solicitud pendiente sin respuesta | `CANCELADA` por el sistema al vencer `responder_hasta`, con aviso | AGE-06 | 1 |
| CP-CIT-07 (M) | Marcar No asistió y luego corregirlo | Se descuenta la inasistencia del paciente | PAC-08 | 2 |
| CP-CIT-08 (M) | Corregir a "sí vino" una cita que el cierre automático marcó como inasistencia ayer | `ATENDIDA`, falta descontada y motivo en auditoría; a los 8 días ya no se puede | AGE-20 | 1 |
| CP-CIT-09 | Corregir a "no vino" una cita cerrada automáticamente | `NO_ASISTIO`; rechazado si hay nota firmada | AGE-20 | 1 |
| CP-CIT-10 | Mover una cita pendiente de aprobación | La nueva queda `PENDIENTE` | AGE-14 | 1 |
| CP-CIT-11 | Pago y vencimiento de la retención a la vez, en ambos órdenes | Una sola cita o un crédito; ningún pago perdido | AGE-06 | 1 |
| CP-CIT-12 | Crear una cita a las 19:30, fuera de horario, y otra normal encima | La segunda es rechazada | AGE-09 | 1 |
| CP-CIT-13 (M) | Dejar una cita `EN_SALA` al terminar el día | Al día siguiente aparece en "Sin cerrar" | AGE-20 | 2 |

### 4.5 Reserva online

| ID | Pasos | Resultado esperado | Requisito | Prior. |
|---|---|---|---|:-:|
| CP-RES-01 (M) | Paciente nuevo reserva Limpieza desde el celular | Confirmada en menos de 60 s y visible en el panel | RES-01..08 | 1 |
| CP-RES-02 (M) | Cerrar la página después de elegir la hora | El horario vuelve a estar libre en ≤ 8 min | RES-04 | 1 |
| CP-RES-03 (M) | Pulsar dos veces "Confirmar" con internet lento | Una sola cita | TRV-04 | 1 |
| CP-RES-04 (M) | La madre reserva para su hijo | Cita a nombre del hijo; la ficha de la madre no cambia | PAC-04 | 1 |
| CP-RES-05 (M) | Reservar Consulta, que requiere aprobación | Queda `PENDIENTE` y el texto dice "Solicitud recibida" | RES-10 | 1 |
| CP-RES-06 | Usar la retención de otra persona | Rechazado | RES-09 | 1 |
| CP-RES-07 (M) | Cancelar fuera del plazo permitido | No puede; ve el contacto del consultorio | RES-13 | 2 |
| CP-RES-08 (M) | Compartir el enlace por WhatsApp | Vista previa con foto, nombre y especialidad | RES-15 | 2 |
| CP-RES-09 | Fallar el código OTP 5 veces | Código anulado; debe pedir otro | USR-08 | 1 |
| CP-RES-10 | WhatsApp caído y paciente sin email | Cita `PENDIENTE` de verificar el teléfono; no ve pacientes asociados | USR-08 | 1 |
| CP-RES-11 | Escribir el código correcto 9 min después de elegir la hora | La reserva se completa | RES-04 | 2 |
| CP-RES-12 (M) | Abrir el enlace de una cita ya reprogramada | Muestra la cita vigente | RES-11 | 2 |
| CP-RES-13 | Paciente con 2 inasistencias reserva en una clínica que no cobra online | `PENDIENTE` de aprobación | PAC-09 | 1 |

### 4.6 Recordatorios

| ID | Pasos | Resultado esperado | Requisito | Prior. |
|---|---|---|---|:-:|
| CP-NOT-01 | Cita para el miércoles a las 10:00 | Recordatorios el martes 10:00 y el miércoles 08:00 | NOT-03 | 1 |
| CP-NOT-02 | Cancelar esa cita antes de los avisos | No sale ninguno | NOT-03 | 1 |
| CP-NOT-03 | Recordatorios previstos a las 23:30 y a las 06:30 | Salen a las 20:00 de ese día y a las 07:00 | NOT-05 | 1 |
| CP-NOT-04 | Detener el sistema justo después de crear la cita | Al volver, los recordatorios existen una sola vez | ROB-01 | 1 |
| CP-NOT-05 | WhatsApp caído al confirmar una reserva | La reserva se completa y el aviso llega por email | ROB-37 | 1 |
| CP-NOT-06 (M) | Pulsar "Confirmo" en el mensaje simulado | Check verde en la agenda en menos de 5 s | NOT-06 | 1 |
| CP-NOT-07 | Revisar los textos de todas las plantillas | Ningún dato clínico | TRV-14 | 1 |
| CP-NOT-08 | Procesar `CitaConfirmada` después de `CitaCancelada` | Ningún recordatorio sale | ROB-02 | 1 |
| CP-NOT-09 | Detener el sistema justo durante un envío, sin webhook posterior | A los 10 min pasa a `FALLIDA` y sale por email | NOT-08 | 1 |
| CP-NOT-10 (M) | Pulsar "Cancelar" en el recordatorio de una cita ya movida | Muestra la fecha nueva y pide confirmar | NOT-06 | 1 |
| CP-NOT-11 | María Pérez, paciente de A y B, escribe texto libre | Se le pregunta a cuál; ninguna lo ve antes | NOT-06 | 1 |
| CP-NOT-12 | Recordatorio de 24 h enviado y no entregado en 3 h | Sale por email o aparece en la lista para llamar | NOT-08 | 2 |
| CP-NOT-13 | Un consumidor que siempre falla | Tras 10 intentos queda Fallida, con alerta y reenvío manual | ROB-01 | 2 |

### 4.7 Ficha clínica

| ID | Pasos | Resultado esperado | Requisito | Prior. |
|---|---|---|---|:-:|
| CP-FIC-01 (M) | Abrir la cita del paciente con alergia grave | La alergia se ve en rojo, sin buscarla | PAC-11 | 1 |
| CP-FIC-02 (M) | Editar una nota ya firmada | No se puede; solo agregar una adenda | PAC-13 | 1 |
| CP-FIC-03 | Leer la nota directamente en la base de datos | Texto cifrado | TRV-09 | 1 |
| CP-FIC-04 | Abrir una ficha clínica | Queda registrado quién y cuándo | TRV-15 | 1 |
| CP-FIC-05 (M) | Crear a "Jose Perez" con un teléfono ya registrado | Pregunta "¿Es este paciente?" | PAC-03 | 2 |
| CP-FIC-06 | Cierre automático de una cita con la nota en borrador | La nota sigue sin firmar y aparece en "Notas sin firmar" | PAC-13 | 1 |
| CP-FIC-07 | Quitar el bloqueo por inasistencias y ejecutar el recálculo nocturno | El paciente sigue sin bloqueo | PAC-10 | 1 |

### 4.8 Pagos y caja (desde M7)

| ID | Pasos | Resultado esperado | Requisito | Prior. |
|---|---|---|---|:-:|
| CP-PAG-01 (M) | Reservar Endodoncia y pagar el QR simulado | Cita `CONFIRMADA` en menos de 10 s | PAG-01 | 1 |
| CP-PAG-02 | Pagar después de vencer, con el horario libre | Se crea una cita nueva `CONFIRMADA` | PAG-01 | 1 |
| CP-PAG-03 | Pagar después de vencer, con el horario tomado | Crédito para el paciente y aviso; nunca dos citas | PAG-01 | 1 |
| CP-PAG-04 | La pasarela avisa dos veces el mismo pago | Un solo pago registrado | PAG-03 | 1 |
| CP-PAG-05 (M) | Subir un comprobante de QR estático | `PENDIENTE` hasta que recepción lo verifica | PAG-01 | 1 |
| CP-PAG-06 (M) | Cerrar la caja con Bs 10 de diferencia | Exige una observación | PAG-14 | 2 |
| CP-PAG-07 | Pagar en el último minuto del QR y perder el webhook | La conciliación lo encuentra y aplica el pago | PAG-02 | 1 |
| CP-PAG-08 (M) | Subir el comprobante 1 h después de vencer | `EN_VERIFICACION`; recepción elige cita, crédito o devolución | PAG-01 | 1 |
| CP-PAG-09 | Usar Bs 60 de un crédito de Bs 100 | Quedan Bs 40 con el mismo vencimiento | PAG-06 | 1 |
| CP-PAG-10 (M) | Reservar un servicio con adelanto y aprobación | Primero se aprueba, luego se paga; nunca `CONFIRMADA` sin ambos | `06` §3 | 1 |
| CP-PAG-11 | Anular el único pago de un cobro | Pago `ANULADO`, cobro `PENDIENTE` y agenda sin pagar | PAG-15 | 1 |

---

## 5. Flujo manual para buscar bugs

### 5.1 Al cerrar cada módulo

| Paso | Qué hacer | Tiempo aprox. |
|---|---|---|
| 1. Preparar | Desplegar en staging y cargar los datos de prueba | 15 min |
| 2. Casos nuevos | Ejecutar los casos (M) del módulo y anotar pasa o falla | 45 min |
| 3. Regresión | Recorrer la lista de §5.2 | 45 min |
| 4. Exploración | Dos sesiones libres, con un tema de §5.3 | 2 × 30 min |
| 5. Reportar | Un reporte por cada bug, con la plantilla de §6 | — |
| 6. Decidir | Con la gravedad de §6: publicar o corregir antes | 15 min |

Conviene que pruebe alguien distinto de quien programó esa parte. Si trabajas solo, hazlo al día siguiente y siguiendo la lista.

### 5.2 Lista de regresión

Se hace antes de **cada versión**. Al inicio incluye solo lo que ya esté construido.

- [ ] Entrar, salir y recuperar la contraseña.
- [ ] Cambiar de clínica y comprobar que cambian los datos.
- [ ] Crear una cita desde el panel para un paciente existente y para uno nuevo.
- [ ] Mover, deshacer y cancelar una cita.
- [ ] Bloquear una tarde y comprobar que desaparece de la reserva online.
- [ ] Reservar online desde un celular real, de principio a fin.
- [ ] Reprogramar y cancelar desde el enlace del paciente.
- [ ] Recibir la confirmación y responder el recordatorio.
- [ ] Marcar llegada, atender, escribir la nota y firmarla.
- [ ] Marcar una inasistencia y ver el contador en la ficha.
- [ ] Entrar como recepción y comprobar que no se ven notas clínicas.
- [ ] Intentar abrir un paciente de otra clínica.
- [ ] Cobrar, emitir el recibo y cerrar la caja (desde M7).

### 5.3 Temas para explorar

Elige uno, trabaja 30 minutos y anota todo lo raro, aunque no estés seguro de que sea un bug.

- **Internet malo:** 3G lento, cortar la conexión a mitad de una reserva.
- **Impaciencia:** doble clic, botón Atrás, recargar, dos pestañas abiertas.
- **Dos personas a la vez:** recepción y paciente sobre el mismo horario.
- **Datos raros:** nombres muy largos, apóstrofes y eñes, teléfonos extranjeros, fechas imposibles.
- **Límites de tiempo:** medianoche, fin de mes, feriados, último horario del día.
- **Pantalla pequeña:** celular de 360 px, letra grande, teclado abierto.
- **Usuario nuevo:** hacer una tarea sin ayuda y anotar dónde se duda.

### 5.4 Dispositivos

| Dispositivo | Navegador | Qué se prueba |
|---|---|---|
| Android de gama media | Chrome | Reserva online completa y agenda del profesional |
| iPhone | Safari | Reserva online completa e instalación como PWA |
| PC con Windows | Chrome y Edge | Panel completo |
| Celular con 4G limitado | Chrome | Velocidad de la página pública |

---

## 6. Reporte y seguimiento de bugs

### Plantilla

```
Título:       [Módulo] qué falla, en una línea
Gravedad:     Bloqueante / Grave / Media / Leve
Dónde:        staging o producción · versión · dispositivo y navegador
Usuario:      rol y clínica de prueba
Pasos:        1. ...  2. ...  3. ...
Esperado:     qué debía pasar (caso CP-... o requisito, si existe)
Obtenido:     qué pasó
Frecuencia:   siempre / a veces / una vez
Evidencia:    captura o video, código de la cita, requestId del error
```

Nunca incluir datos reales de pacientes: en capturas de producción, tapar nombres, teléfonos y notas.

### Gravedad

| Gravedad | Ejemplos | Qué se hace |
|---|---|---|
| **Bloqueante** | Datos de otra clínica visibles, doble reserva, pérdida de datos, nadie puede entrar | No se publica. En producción: se atiende de inmediato y se vuelve a la versión anterior |
| **Grave** | No salen recordatorios, no se puede reservar o cobrar | No se publica. En producción: el mismo día |
| **Media** | Falla algo que tiene otra forma de hacerse | Antes de cerrar el módulo actual o en el siguiente |
| **Leve** | Texto, alineación, detalle visual | Cuando haya espacio |

### Ciclo de vida

```
Reportado ──► Confirmado ──► En arreglo ──► En staging ──► Verificado ──► Cerrado
     └──► Descartado (duplicado o no es un bug)      └──► si sigue fallando, vuelve a En arreglo
```

**Regla principal:** antes de corregir un bug Bloqueante o Grave se escribe una prueba automática que falle por esa causa. Al corregirlo, la prueba pasa y queda para siempre.

---

## 7. Cuándo se puede publicar

- [ ] Todas las pruebas automáticas pasan, incluidas las de límites entre módulos.
- [ ] Todos los casos de prioridad 1 de lo ya construido pasan.
- [ ] La lista de regresión está completa.
- [ ] No hay bugs Bloqueantes ni Graves abiertos.
- [ ] Los bugs Medios abiertos tienen una alternativa conocida.
- [ ] El respaldo previo está verificado.

## 8. Qué casos se escriben en cada módulo

| Paso | Casos |
|---|---|
| M0 | CP-AIS-02, 03, 04 y 06, CP-PER-05, sobre lo ya construido; prueba de límites entre módulos |
| M1 | CP-PLA-01 a 03, CP-PER-03 y 04; CP-PER-03 se amplía en cada módulo |
| M2 | Criterios de aceptación de `04_PROFESIONALES_SERVICIOS` §8 |
| M3 | CP-AIS-01 y 07, CP-PER-02, CP-FIC-02 a 05 y 07 |
| M4 | CP-DIS-01 a 06, CP-CIT-01 a 10, 12 y 13, CP-PER-01, CP-FIC-01 y 06, CP-NOT-13. CP-CIT-11 con un pago simulado, y se repite en M7 |
| M5 | CP-RES-01 a 13 |
| M6 | CP-NOT-01 a 12, CP-AIS-05 |
| M7 | CP-PAG-01 a 11, CP-CIT-11 |
| M8 | Se agregan con cada ampliación |

Estos casos cubren lo más riesgoso, no los 234 requisitos. Los demás se prueban con los criterios de aceptación de cada documento, y se convierten en casos al empezar su módulo.
