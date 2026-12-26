# 11 — Plan de construcción modular

Orden en que se construye el sistema, módulo por módulo, con lo que cada uno necesita, cómo se prueba solo y cuándo se da por cerrado.

> **En breve:** se construye de M0 a M6, se hace el piloto con 1 o 2 clínicas, sigue M7 y se lanza. M8 agrupa las ampliaciones. No se empieza un módulo sin cerrar el anterior.

Los códigos `M0` a `M8` son **pasos de construcción**. No tienen una duración fija: cada uno termina cuando cumple su condición de cierre.

---

## 1. Orden general

| Paso | Qué se construye | Se cierra cuando… |
|---|---|---|
| **M0** | Base: proyecto, login y aislamiento | Una clínica no puede ver datos de otra |
| **M1** | Plataforma y usuarios | Se crea una clínica con su equipo y permisos |
| **M2** | Profesionales, servicios y horarios | Se configura la semana de un profesional |
| **M3** | Pacientes y ficha clínica | Se registra, busca y atiende a un paciente |
| **M4** | Agenda y panel | 50 reservas a la vez producen una sola cita |
| **M5** | Reserva online | Un paciente reserva desde su celular |
| **M6** | Notificaciones | Los recordatorios salen una sola vez |
| **Piloto** | Preparación y prueba con 1 o 2 clínicas | Se cumplen §6 y las métricas de §5 |
| **M7** | Pagos y caja | Un adelanto por QR confirma la cita |
| **Lanzamiento** | Seguridad, VPS propio y administración completa | El sistema está listo para cobrar |
| **M8** | Ampliaciones | Cada una se cierra por separado |

**MVP = M0 a M6.** De cada módulo se construye primero solo lo del MVP. Lo demás está asignado a un paso posterior.

## 2. Cómo se construye cada módulo

Siempre los mismos seis pasos:

1. **Preparar:** leer su documento y resolver los pendientes que lo bloquean (`12_DECISIONES_Y_PENDIENTES` §2).
2. **Base de datos:** migración con `organizacion_id`, RLS y restricciones.
3. **Backend:** reglas de negocio, API y permisos.
4. **Pruebas:** el módulo solo, con los demás simulados (`15_PRUEBAS_Y_CALIDAD` §2), y sus casos.
5. **Pantalla:** interfaz conectada a la API.
6. **Cierre:** flujo manual (`15` §5), corrección de bugs y avance en `13_MATRIZ_COBERTURA`.

### Condiciones para cerrar un módulo
- [ ] Cumple su condición de §1 y los criterios de aceptación de su documento.
- [ ] Sus casos de prueba y los de los módulos anteriores pasan.
- [ ] No tiene bugs Bloqueantes ni Graves abiertos.
- [ ] La prueba de límites confirma que solo usa los módulos permitidos (`00_ARQUITECTURA_DOCKER` §3).
- [ ] Funciona en celular.
- [ ] La línea **Estado** de `CLAUDE.md` está actualizada.

## 3. Módulos paso a paso

### M0 — Base
- **Documentos:** 00, 01, 03 y 14 (§1, §2).
- **Módulos de código:** `compartido`, `auditoria`, `mensajeria` (email real y WhatsApp simulado), login de `identidad` y las tablas de organización.
- **Se construye:**
  - Repositorio con `backend/` y `frontend/`, Docker de desarrollo con PostgreSQL y Mailpit.
  - Confirmar y fijar versiones compatibles de Spring Boot, Spring Modulith, db-scheduler y WAL-G.
  - CI en GitHub Actions; el VPS solo descarga imágenes. Cliente TypeScript generado desde OpenAPI.
  - Primera migración con RLS, contexto de organización, llavero de cifrado, auditoría y respaldos con WAL-G.
  - Login, recuperación de contraseña y cambio de clínica.
- **En paralelo:** iniciar la verificación de empresa en Meta, porque puede tardar.
- **Casos:** CP-AIS-02, 03, 04 y 06, CP-PER-05.
- **Requisitos:** TRV-01..08, TRV-15, USR-01..05, ROB-03, ROB-04, ROB-06, ROB-07, ROB-10, ROB-31, ROB-35, ROB-36, ROB-38.

### M1 — Plataforma y usuarios
- **Documentos:** 02 y 03. **Necesita:** M0.
- **Módulos de código:** `plataforma`, `identidad`.
- **Se construye:** registro de la clínica, primer paso del asistente inicial, perfil médico u odontológico, planes con pago manual, invitaciones, roles y permisos, administración básica de clínicas.
- **Simulado:** la pasarela de pago.
- **Casos:** CP-PLA-01 a 03, CP-PER-03 y 04. CP-PER-03 se amplía con cada módulo.
- **Requisitos:** PLT-01..08, PLT-11, PLT-12, PLT-18, USR-11..13, OPE-09, TRV-16.

### M2 — Profesionales, servicios y horarios
- **Documentos:** 04. **Necesita:** M1.
- **Módulo de código:** `profesionales`.
- **Se construye:** profesionales y su vínculo con usuarios, sedes, servicios con plantillas, horario semanal, vacaciones, feriados precargados, vista de disponibilidad efectiva y pasos 2 a 4 del asistente.
- **En paralelo:** prototipo en Figma de la agenda y la reserva online, probado con usuarios reales. Sus hallazgos se aplican en M4 y M5.
- **Casos:** los criterios de aceptación de `04_PROFESIONALES_SERVICIOS`. El aviso de citas afectadas se completa en M4.
- **Requisitos:** PLT-03, PLT-15, PRO-01..05, PRO-07..09, PRO-11..19, ROB-33 (PLT-15: solo la carga inicial).

### M3 — Pacientes y ficha clínica
- **Documentos:** 05. **Necesita:** M2.
- **Módulo de código:** `pacientes`.
- **Se construye:** registro, búsqueda, duplicados, menores con tutor, importación, antecedentes, alergias, notas firmadas con adendas, archivos cifrados, consentimientos y contador de inasistencias.
- **Simulado:** los avisos de Agenda (atendió o faltó), con llamadas de prueba.
- **Casos:** CP-AIS-01 y 07, CP-PER-02, CP-FIC-02 a 05 y 07.
- **Requisitos:** PAC-01..13, PAC-15, OPE-04, USR-14, USR-15, TRV-09, TRV-10, TRV-12..14, ROB-22, ROB-32 (PAC-09: el bloqueo; el adelanto llega en M7).

### M4 — Agenda y panel
- **Documentos:** 06 y 07. **Necesita:** M2 y M3. Es el módulo más importante y el más delicado.
- **Módulo de código:** `agenda`.
- **Se construye, en este orden:**
  1. Motor de disponibilidad, con todas sus pruebas antes de seguir.
  2. Citas, estados y restricción contra la doble reserva.
  3. Registro de eventos entre módulos.
  4. Calendario, pantalla "Hoy", panel de la cita y atención del profesional.
- **Simulado:** Pagos, que responde siempre "sin adelanto" y "no puede cobrar online".
- **Casos:** CP-DIS-01 a 06, CP-CIT-01 a 13, CP-PER-01, CP-FIC-01 y 06, CP-NOT-13.
- **Requisitos:** AGE-01..09, AGE-12..14, AGE-16, AGE-18..21, OPE-01..03, OPE-05, OPE-10, OPE-11, USR-16, ROB-01, ROB-02, ROB-18, ROB-25.

### M5 — Reserva online
- **Documentos:** 08. **Necesita:** M4.
- **Módulo de código:** `reservapublica`.
- **Se construye:** página pública de la clínica y del profesional, flujo de reserva, verificación del teléfono, enlace para gestionar la cita, QR imprimible, widget y publicación (último paso del asistente).
- **Simulado:** WhatsApp; el código de verificación se ve en la bandeja de pruebas.
- **Casos:** CP-RES-01 a 13.
- **Requisitos:** RES-01..06, RES-08..18, AGE-11, AGE-15, USR-08, USR-09, PLT-03, TRV-11, TRV-17, ROB-23, ROB-34.

### M6 — Notificaciones
- **Documentos:** 09 y 14 (§4). **Necesita:** M4 y M5, y las plantillas aprobadas por Meta.
- **Módulos de código:** `notificaciones` y conexión real de `mensajeria` con WhatsApp.
- **Se construye:** confirmaciones, recordatorios con botones, respuestas, horario silencioso, reintentos, cambio a email y avisos internos.
- **Casos:** CP-NOT-01 a 12, CP-AIS-05.
- **Requisitos:** NOT-01..15, OPE-12, PLT-09, ROB-13..15, ROB-20, ROB-21, ROB-37 (NOT-15: el número compartido).

### Piloto
- **Documentos:** 14 y 15. **Necesita:** M0 a M6 cerrados.
- **Se prepara:** reportes básicos, alertas, prueba de restauración, plan de recuperación, manuales de incidentes, herramienta de soporte, contrato con las clínicas y medición de memoria en el VPS.
- **Requisitos:** OPE-08, ROB-08, ROB-11, ROB-16, ROB-17, ROB-19, ROB-27, ROB-28, ROB-30 (ROB-19: escenario "Piloto").
- Las condiciones para empezar están en §6 y las métricas en §5.

### M7 — Pagos y caja
- **Documentos:** 10. **Necesita:** M4 a M6 y elegir la pasarela (P-03).
- **Módulos de código:** `pagos`, `pasarela`.
- **Se construye, en este orden:**
  1. QR estático con comprobante.
  2. Cobros, recibos y caja.
  3. Pasarela automática, adelantos, créditos y política de cancelación.
- **Casos:** CP-PAG-01 a 11, y CP-CIT-11 con la pasarela simulada.
- **Requisitos:** PAG-01..10, PAG-12..18, PAG-20, PRO-10, RES-07, PAC-09, OPE-07 (PAC-09: el adelanto por inasistencias).

### Lanzamiento
- **Documentos:** 02, 07 y 14. **Necesita:** el piloto evaluado y M7.
- **Se construye:** mudanza al **VPS propio antes del primer cliente que pague**, despliegue sin caída, administración completa de clientes, doble factor, exportaciones, instalación como PWA, recorrido guiado y prueba de seguridad externa.
- **Requisitos:** PLT-10, PLT-13..17, USR-06, USR-07, OPE-13..16, PAC-16, PAC-17, ROB-05, ROB-09, ROB-12, ROB-19, ROB-24, ROB-26, ROB-29, ROB-39 (PLT-15: la pantalla de gestión; ROB-19: los demás escenarios).

### M8 — Ampliaciones
Se construyen de una en una. El orden lo deciden los resultados del piloto.

| Ampliación | Requisitos | Documento |
|---|---|---|
| **M8-A** Lista de espera y controles periódicos | AGE-22..26, PAC-18..20, OPE-06 | 05, 06 |
| **M8-B** Clínicas grandes: recursos, citas recurrentes, cancelación masiva, comisiones, número de WhatsApp propio | PRO-06, AGE-10, AGE-17, PAG-19, NOT-15 | 04, 06, 09, 10 |
| **M8-C** Bot de WhatsApp y cuenta de paciente | RES-21..23, USR-10 | 03, 08 |
| **M8-D** Odontología: odontograma, plan de tratamiento y paquetes | PAC-21..23, PAG-11 | 05, 10 |
| **M8-E** Plantillas clínicas, recetas y certificados | PAC-14 | 05 |
| **M8-F** Videoconsulta | AGE-27 | 06 |
| **M8-G** Directorio y opiniones | RES-19..20 | 08 |
| **M8-H** Sistema instalado con licencia | PLT-19 | 02 |
| **M8-I** Factura electrónica SIAT | P-06 | 12 |

## 4. Pruebas de integración (escenarios E2E con Playwright)

| # | Escenario | Paso |
|---|---|---|
| E2E-01 | Registro → asistente → publicar página → abrir página pública | M5 |
| E2E-02 | Paciente nuevo reserva online con OTP → cita visible en el panel en tiempo real | M5 |
| E2E-03 | Dos navegadores intentan el mismo horario → uno recibe "horario tomado" con alternativas | M5 |
| E2E-04 | Recordatorio 24 h → botón "Confirmo" (webhook simulado) → check en agenda | M6 |
| E2E-05 | Paciente cancela desde enlace dentro del plazo → horario liberado → aparece online | M5 |
| E2E-06 | Paciente cancela fuera de plazo → ve contacto del consultorio | M5 |
| E2E-07 | Cita no atendida → marcada NO_ASISTIO → al 2.º caso se exige adelanto | M7 |
| E2E-08 | Reserva con adelanto QR (simulado) → pago → cita confirmada | M7 |
| E2E-09 | Retención vence sin pago → horario liberado | M7 |
| E2E-10 | Cancelación libera hueco → oferta a lista de espera → acepta → cita creada | M8 |
| E2E-11 | Profesional crea vacaciones sobre citas existentes → avisa a pacientes → reprograman | M8 |
| E2E-12 | Recepción asignada a Dr. A no puede ver citas del Dr. B | M4 |
| E2E-13 | Profesional atiende: llegada → atender → nota → firmar → cobrar → recibo | M7 |
| E2E-14 | Cierre de caja con diferencia | M7 |
| E2E-15 | El proceso `api` se detiene de golpe durante 100 reservas → al volver, cada cita tiene sus recordatorios una sola vez | M6 |
| E2E-16 | WhatsApp caído (simulado) → la reserva se completa y la confirmación llega por email | M6 |
| E2E-17 | Despliegue blue/green con k6 generando reservas → 0 errores | Lanzamiento |
| E2E-18 | Restaurar la BD a un momento exacto en staging y verificar consultas de control | Piloto |

## 5. Plan piloto (después de M6)

- **Etapas**: empieza con 1 o 2 clínicas en el VPS actual. Se amplía a 5–10 profesionales solo si la memoria y la CPU lo permiten, o ya en el VPS propio.
- **Participantes**: 5–10 profesionales de Cochabamba (al menos 3 odontólogos, 2 médicos, 1 psicólogo/nutricionista), con y sin secretaria.
- **Duración**: 6 semanas, gratis, a cambio de entrevistas cada 2 semanas.
- **Antes de empezar**: medir línea base de 2 semanas (inasistencias, llamadas/mensajes para agendar, tiempo de la secretaria agendando).
- **Métricas de éxito**:
  - ≥ 30 % de las citas reservadas online al final del piloto.
  - Reducción de inasistencias ≥ 25 % frente a la línea base.
  - ≥ 70 % de recordatorios confirmados por el paciente.
  - Tiempo para crear una cita en panel < 20 s.
  - Al menos 6 de 10 dicen que pagarían el plan Profesional.
- **Soporte**: grupo de WhatsApp con los pilotos, respuesta en < 2 h en horario laboral.

## 6. Lista de verificación de robustez antes del piloto

El piloto empieza **solo** si se cumple todo lo siguiente:

- [ ] Restauración a un momento exacto probada en staging, con tiempo medido (ROB-07, ROB-08).
- [ ] Copia de las claves de cifrado fuera del servidor, verificada por dos personas (ROB-06).
- [ ] Prueba de aislamiento RLS con concurrencia en verde (ROB-03).
- [ ] Casos de prioridad 1 y lista de regresión completos, sin bugs Bloqueantes ni Graves abiertos (`15_PRUEBAS_Y_CALIDAD` §7).
- [ ] Registro de eventos y consumidores idempotentes probados con fallas (ROB-01, ROB-02, ROB-20).
- [ ] Despliegue y vuelta atrás probados, con el tiempo de corte medido.
- [ ] Al menos 2 GB de memoria disponible en el VPS con los demás proyectos funcionando, y límites de memoria activos.
- [ ] Alertas críticas configuradas y probadas, con llegada al celular del responsable (ROB-16).
- [ ] Número de WhatsApp de respaldo verificado y con plantillas aprobadas (ROB-14).
- [ ] Runbooks de los 4 incidentes más probables escritos (ROB-27).
- [ ] Contrato de encargo de tratamiento y política de privacidad publicados (ROB-30, ROB-31).
- [ ] Prueba de carga "piloto" superada con los mismos límites de CPU y memoria del VPS (ROB-19).

## 7. Seguimiento

- Un tablero (GitHub Projects o similar) con una columna por estado: Pendiente → En curso → En prueba → Cerrado. Cada tarea lleva el código de su requisito.
- Trabajar en **un solo módulo a la vez**. Con dos desarrolladores, uno puede adelantar la pantalla mientras el otro termina el backend del mismo módulo.
- Un bug de un módulo ya cerrado se atiende según su gravedad (`15` §6); no reabre el módulo completo.
- Al cerrar cada módulo, mostrarlo a un profesional o a una secretaria real antes de empezar el siguiente.
- Después de M2, comparar el tiempo real con lo esperado y estimar el resto con ese dato (P-14).
