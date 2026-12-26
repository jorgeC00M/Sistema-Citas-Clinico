# 14 — Robustez y operación

> **En breve:** lo imprescindible antes del piloto es §1 (datos y aislamiento), §2 (respaldos) y la tabla de alertas de §5. Lo demás se agrega según la tabla de §12.

Qué hace falta para que el sistema **no pierda datos, no se caiga por un solo fallo, se recupere rápido y se pueda operar y dar soporte** con un equipo pequeño. Complementa a `00_ARQUITECTURA_DOCKER` y `01_TRANSVERSAL`.

Prefijo de requisitos: **ROB**.

---

## 1. Integridad de datos y eventos

### 1.1 Registro transaccional de eventos (outbox)
Problema: si la cita se guarda pero el proceso se detiene antes de atender el evento `CitaConfirmada`, el recordatorio nunca se programa y nadie se entera.

- **ROB-01** Todo evento de dominio usa el **registro de publicaciones de Spring Modulith**, que lo guarda en la tabla `event_publication` **dentro de la misma transacción** que el cambio.
  - Los módulos lo atienden con `@ApplicationModuleListener`: después de confirmar el cambio, en otra transacción.
  - Cada publicación se marca como completada solo cuando su consumidor termina bien.
  - Las incompletas **no se reintentan solas**: una tarea de db-scheduler las reenvía cada minuto, y también al arrancar. Tras **10 intentos** fallidos, la publicación pasa a **Fallida**: deja de reenviarse, dispara una alerta y el superadmin puede reenviarla a mano después de corregir la causa.
  - Cada evento lleva `eventoId`, `organizacionId` y los identificadores necesarios. **Nunca datos clínicos ni de contacto**, porque la tabla es global y no tiene RLS.

- **ROB-02** Consumidores idempotentes: cada consumidor registra en `evento_procesado (consumidor, evento_id)` con clave única, dentro de su propia transacción. Un evento entregado dos veces no programa dos recordatorios ni cobra dos veces. Además, **vuelven a leer el estado actual** antes de actuar: un `CitaConfirmada` que se procesa después de `CitaCancelada` no programa nada.
- Alerta si hay eventos pendientes con más de 2 minutos de antigüedad (ver ROB-16).
- Los eventos publicados se borran a los 30 días (ROB-24).

### 1.2 Aislamiento entre organizaciones con RLS
Problema: `SET LOCAL` solo vale dentro de una transacción; con un pool de conexiones, una consulta fuera de transacción podría ejecutarse sin organización o con la de otra petición.

- **ROB-03** Reglas obligatorias:
  1. Un `JpaTransactionManager` propio ejecuta `SELECT set_config('app.organizacion_id', ?, true)` al iniciar **cada** transacción, con el valor de `ContextoOrganizacion`. ArchUnit prohíbe usar `DataSource` o `Connection` fuera del módulo `compartido` y exige `@Transactional` en los servicios.
  2. Las consultas SQL nativas no pasan por los filtros de Hibernate: dependen de RLS y además incluyen `organizacion_id` de forma explícita.
  3. Las políticas RLS usan `current_setting('app.organizacion_id', true)`: si la variable está vacía, la consulta **no devuelve filas** (denegación por defecto).
  4. El usuario de BD de la aplicación no es dueño de las tablas y no tiene `BYPASSRLS`; las tablas llevan `FORCE ROW LEVEL SECURITY`. Flyway usa otro usuario, solo durante las migraciones. Las tareas de plataforma que recorren todas las organizaciones (superadmin, jobs nocturnos) usan un usuario distinto, con acceso solo a las vistas o funciones necesarias.
  5. Tareas, eventos y otros hilos fijan el contexto de forma explícita con el `organizacionId` que llevan en sus datos; no se hereda. Las claves de caché siempre lo incluyen, y la caché de segundo nivel de Hibernate está desactivada.
  6. Prueba automática: 200 peticiones concurrentes de dos organizaciones intercaladas, verificando que ninguna respuesta contiene datos de la otra. Otra prueba ejecuta una consulta sin contexto y espera 0 filas.

### 1.3 Gestión de claves de cifrado
Problema: con una sola clave fija, si se filtra no se puede cambiar; si se pierde, se pierden las historias clínicas.

- **ROB-04** Llavero versionado: `DATA_ENCRYPTION_KEYS` contiene varias claves con identificador (`k1`, `k2`, …) y una marcada como activa. Cada valor cifrado se guarda con su prefijo de versión (`k2:base64(iv|tag|ciphertext)`). Se cifra siempre con la activa y se descifra con la que indique el prefijo.
- **ROB-05** Rotación: agregar una clave nueva → marcarla activa → job `recifrar` que recorre los campos y adjuntos en lotes y los vuelve a cifrar → cuando no queda nada con la clave vieja, se retira. Se rota cada 12 meses y de inmediato ante sospecha de filtración.
- **ROB-06** Custodia: copia de las claves **fuera del servidor y separada de los respaldos** (gestor de contraseñas de la empresa + sobre sellado o USB cifrado), accesible por dos personas. Un respaldo de BD sin la clave correspondiente no sirve; el procedimiento de restauración (ROB-08) incluye recuperar la clave.

### 1.4 Auditoría a prueba de manipulación
- **ROB-22** Cada registro de `auditoria` guarda `hash = SHA-256(hash_anterior + contenido)` por organización. Un job diario verifica la cadena y alerta si se rompe. Copia diaria de la auditoría a almacenamiento con bloqueo de objetos (modo solo escritura, retención 5 años).

## 2. Respaldos y recuperación

- **ROB-07** Respaldos continuos de PostgreSQL con **WAL-G**: respaldo completo semanal, incremental diario y archivado continuo de WAL a almacenamiento S3 externo, cifrado. Permite recuperar el estado de cualquier minuto de los últimos 30 días. **RPO ≤ 5 minutos.**
- **ROB-08** Prueba de restauración **automatizada mensual** en staging: restaurar a un momento concreto, verificar con consultas de control (conteos, última cita) y registrar la duración. Si falla, alerta crítica.
- **ROB-11** Plan de recuperación ante desastre (manual en `infra/runbooks/recuperacion.md`):
  - Escenarios: pérdida total del VPS, BD corrupta, borrado accidental, proveedor de hosting caído.
  - Pasos para levantar todo en un servidor nuevo: infraestructura reproducible (script de aprovisionamiento + `docker compose`), recuperar claves (ROB-06), restaurar BD y archivos, cambiar DNS (TTL bajo de 5 min).
  - **RTO ≤ 4 horas.** Simulacro cada 3 meses, con tiempo medido.
- **ROB-12** Para el lanzamiento: réplica de PostgreSQL en *streaming* en un segundo proveedor u otra región, promovible manualmente. Reduce el RTO a menos de 1 hora.

## 3. Despliegues

- **ROB-09** Despliegue *blue/green*, **al pasar al VPS propio** (en el piloto hay un corte breve de madrugada, D-31): se levantan los contenedores nuevos (`api-green`, `web-green`), se espera a que `readiness` responda, el proxy cambia el tráfico y luego se apagan los anteriores. El proceso anterior termina sus tareas en curso antes de apagarse (*graceful shutdown* de 30 s). Volver atrás = cambiar el tráfico al color anterior.
- **ROB-10** Migraciones en dos pasos (*expand/contract*): una versión solo agrega (columnas opcionales, tablas nuevas, escritura doble); una versión posterior elimina lo viejo. Ninguna migración rompe la versión anterior del código. CI verifica que la versión `N-1` pasa sus pruebas contra el esquema `N`. Las migraciones pesadas (índices) usan `CONCURRENTLY`.

## 4. Proveedores externos

### 4.1 WhatsApp
Problema: todas las organizaciones comparten un número; si Meta baja su calidad o lo bloquea, nadie recibe recordatorios.

- **ROB-13** Monitoreo diario (API de Meta) del indicador de calidad del número, del nivel de mensajería y del estado de cada plantilla. Alertas: calidad "media" → aviso; "baja" o plantilla pausada → alerta crítica.
- **ROB-14** **Número de respaldo** ya verificado, con las mismas plantillas aprobadas. Cambio de número en la configuración sin desplegar. Si el principal queda bloqueado, los recordatorios salen por el de respaldo y, mientras tanto, por email.
- **ROB-15** Buenas prácticas para no ser reportado:
  - Solo mensajes transaccionales a quien reservó.
  - Máximo 3 mensajes no solicitados por paciente y cita.
  - Recall y promociones solo con consentimiento.
  - Límite diario de envíos por organización (detecta organizaciones que envían en exceso).
  - Opción "No soy yo / número equivocado" que da de baja el teléfono.

### 4.2 Degradación controlada
- **ROB-37** *Circuit breaker* (Resilience4j) para WhatsApp, email y la pasarela: tras 5 errores seguidos, se deja de llamar al proveedor durante 1 minuto y se usa la alternativa: email en lugar de WhatsApp, QR estático en lugar de la pasarela. El panel muestra un aviso ("Los WhatsApp se están enviando por email temporalmente"). La reserva online **nunca** falla porque un proveedor externo esté caído: la cita se guarda y la notificación se reintenta.

## 5. Observabilidad

- **ROB-17** Métricas técnicas con **Spring Boot Actuator y Micrometer**: latencia p50/p95/p99 por endpoint, errores 5xx, tareas pendientes y fallidas, conexiones a BD, memoria de la JVM y consultas lentas. En el piloto, un panel sencillo para el superadmin y monitoreo externo de disponibilidad y errores, sin datos personales. Prometheus, Grafana y trazas con OpenTelemetry se agregan al haber varios servidores.
- **ROB-16** Métricas y alertas del negocio:

| Indicador | Alerta |
|---|---|
| Recordatorios `PROGRAMADA` o `ENVIANDO` vencidos > 10 min | > 0 → crítica |
| Eventos sin completar > 2 min | crítica |
| Eventos en estado Fallida (10 intentos) | > 0 → crítica |
| Pagos de suscripción en revisión > 24 h | aviso al superadmin |
| Memoria disponible del VPS < 500 MB o uso continuo de swap | crítica |
| Pagos tardíos detectados después de vencer el QR | aviso diario |
| Comprobantes en verificación > 4 h hábiles | aviso a la clínica |
| Tasa de entrega de WhatsApp | < 90 % en 1 h → crítica |
| Errores 409 de doble reserva | pico anómalo → revisar (posible bot) |
| Reservas online por hora | 0 en horario de 08:00 a 20:00 en día hábil → aviso (¿página caída?) |
| Organizaciones activas sin citas en 7 días | informe semanal (riesgo de abandono) |
| Cadena de auditoría | rota → crítica |
| Respaldo / archivado WAL | falla o retraso > 15 min → crítica |

- **ROB-25** `pg_stat_statements` activo desde el piloto; revisión semanal de las 10 consultas más costosas; presupuesto de rendimiento en CI (consulta de disponibilidad con 50.000 citas de prueba < 300 ms).

## 6. Pruebas de robustez

- **ROB-18** Pruebas **basadas en propiedades** (jqwik) del motor de disponibilidad: miles de combinaciones aleatorias de horarios, excepciones, citas y servicios. Propiedades: nunca se ofrece un horario que se solape con una cita activa; todo horario ofrecido cabe completo en un bloque de atención; nunca fuera de la anticipación permitida; el resultado no depende del orden de entrada.
- **ROB-19** Pruebas de carga con **k6** en staging, nunca contra el VPS del piloto, con estos escenarios:
  - "Piloto": 20 usuarios de panel y 10 reservas por minuto, con los límites de CPU y memoria del VPS actual. Es el requisito para empezar el piloto.
  - Los tres siguientes son requisito para el **lanzamiento**, con los recursos del VPS propio:
  - "Lunes 08:00": 300 usuarios de panel y 100 reservas por minuto.
  - "Campaña en redes": 2.000 visitas por minuto a una página pública.
  - "Envío masivo de recordatorios": 5.000 en 10 minutos.
  - Se repiten después de cambios del motor de disponibilidad.
- **ROB-20** Pruebas de fallas: detener de golpe `api` o PostgreSQL durante una reserva y durante un envío de recordatorios; verificar que al volver no se perdió ni se duplicó nada (gracias a ROB-01 y ROB-02). Se ejecutan en CI con Testcontainers al cerrar cada módulo desde M6.
- **ROB-21** Pruebas de contrato nocturnas contra los entornos de prueba de WhatsApp y de la pasarela: si el proveedor cambia su API o sus webhooks, la prueba falla antes de que lo note un cliente.

## 7. Seguridad operativa

- **ROB-36** Secretos: nunca en el repositorio ni en la imagen. En el servidor, cifrados con **sops** (o Docker secrets) y descifrados al desplegar. Rotación cada 12 meses y al salir un miembro del equipo. Acceso SSH solo con llave, sin root, con 2FA en el proveedor de hosting y en GitHub.
- **ROB-38** Cadena de suministro: escaneo de imágenes y dependencias con Trivy en CI (bloquea vulnerabilidades críticas), dependencias con versión fija, imágenes base actualizadas cada mes.
- **ROB-39** Prueba de penetración externa antes del lanzamiento comercial y después de cambios grandes en autenticación o pagos.
- **ROB-23** Abuso de la reserva pública:
  - Detectar patrones: muchas retenciones sin completar desde la misma IP, rango o huella del navegador; muchas reservas con teléfonos distintos y el mismo nombre.
  - Respuesta escalonada: desafío anti-bots → bloqueo temporal de la IP → aviso al superadmin.
  - Botón para recepción "Bloquear este número" (lista negra por organización) y "Reportar reserva falsa".

## 8. Escala de datos

- **ROB-24** Limpieza programada según la tabla de retención. Particionado mensual de `notificacion`, `respuesta_entrante`, `auditoria` e `historial_cita` cuando alguna supere unos 10 millones de filas. Retención:

| Tabla | Retención en BD principal | Después |
|---|---|---|
| `event_publication` (completados) | 30 días | se borra |
| `notificacion` | 24 meses | archivo comprimido 5 años |
| `otp`, claves de idempotencia, citas `EXPIRADA` | 7 días | se borra |
| `auditoria` | 5 años | archivo inmutable (ROB-22) |
| `historial_cita` | igual que la cita | — |
| Logs de aplicación | 30 días | se borra |

## 9. Operación y soporte

- **ROB-26** Página pública de estado (`estado.prollajta.bo`), en un servicio externo al VPS, con el estado del panel, la reserva online, WhatsApp y los pagos. Allí se avisan los incidentes y mantenimientos.
- **ROB-27** Manuales de procedimientos (runbooks) en `infra/runbooks/`, con síntoma, diagnóstico, solución y cómo verificar:
  - "No salen los WhatsApp."
  - "Un pago QR no se confirmó."
  - "Un paciente dice que reservó y no aparece."
  - "La agenda está lenta."
  - "El disco está lleno."
  - "El VPS se quedó sin memoria."
  - "Hay que restaurar los datos de un solo cliente."
  - "Hay que restaurar datos borrados por error."
  - "Hay que rotar una clave."
- **ROB-28** Herramienta de soporte (superadmin): buscar una cita por código o teléfono y ver su **línea de tiempo completa**: creación, cambios de estado, eventos, mensajes con su estado de entrega, respuestas del paciente, pagos y webhooks. No muestra datos clínicos. Cada uso queda auditado.
- **ROB-29** Gestión de incidentes:
  - Severidades: **Crítica** sistema caído o pérdida de datos, **Alta** función clave degradada (WhatsApp, pagos), **Baja** problema menor.
  - Tiempos de respuesta: Crítica en 30 min (24/7 desde el lanzamiento), Alta en 2 h hábiles, Baja en 1 día.
  - Comunicación: página de estado y aviso a las organizaciones afectadas.
  - Informe posterior sin culpables para toda incidencia Crítica o Alta.

## 10. Legal y contractual

- **ROB-30** Contrato de **encargo de tratamiento de datos** aceptado por cada organización al registrarse (anexo de los términos). Define que la organización es **responsable** de los datos de sus pacientes y la plataforma es **encargada**, y establece:
  - Finalidad.
  - Medidas de seguridad.
  - Subencargados: hosting, Meta, email, pasarela.
  - Aviso de incidentes en 72 h.
  - Devolución y eliminación de datos al terminar.
  - Confidencialidad del personal de la plataforma.
- **ROB-31** Ubicación de los datos: la política de privacidad informa en qué país están los servidores y quiénes son los subencargados. La decisión de hosting (P-05) considera la opinión legal (P-07).
- **ROB-32** Consentimientos con valor de prueba:
  - Consentimientos de tratamiento (por ejemplo, cirugía o extracción) firmados en una tablet con firma manuscrita digital, o escaneados.
  - Se guardan con hash, fecha, IP y la versión del texto, y no se pueden editar.
  - En menores firma el tutor registrado (PAC-05), indicando el parentesco.

## 11. Producto y equipo

- **ROB-33** Prototipo navegable (Figma) del flujo de reserva y de la agenda, probado con 5 secretarias o profesionales y 5 pacientes (2 de ellos mayores de 60 años) **antes de construir esas pantallas** (durante M2). Se corrigen los problemas encontrados antes de M4 y M5.
- **ROB-34** Analítica de producto en una tabla propia de PostgreSQL (`evento_uso`), sin datos personales ni de salud: embudo de la reserva online (en qué paso abandonan), uso de funciones del panel, tiempo para crear una cita. Se respeta "No rastrear" del navegador.
- **ROB-35** Continuidad del equipo:
  - Decisiones técnicas registradas (ADR) en `docs/adr/`.
  - Revisión de código obligatoria para fusionar.
  - Al menos dos personas con acceso a producción, claves y proveedores.
  - Guía para que un desarrollador nuevo levante el proyecto con `docker compose up` y datos de prueba en **menos de 1 hora**.

## 12. Resumen por paso

| Paso | Requisitos ROB |
|---|---|
| M0 | ROB-03, ROB-04, ROB-06, ROB-07, ROB-10, ROB-31, ROB-35, ROB-36, ROB-38 |
| M2 | ROB-33 |
| M3 | ROB-22, ROB-32 |
| M4 | ROB-01, ROB-02, ROB-18, ROB-25 |
| M5 | ROB-23, ROB-34 |
| M6 | ROB-13..15, ROB-20, ROB-21, ROB-37 |
| Piloto | ROB-08, ROB-11, ROB-16, ROB-17, ROB-19, ROB-27, ROB-28, ROB-30 |
| Lanzamiento | ROB-05, ROB-09, ROB-12, ROB-19, ROB-24, ROB-26, ROB-29, ROB-39 |

## 13. Criterios de aceptación clave

- Detener de golpe el proceso `api` durante la creación de 100 citas: al volver, las 100 tienen sus recordatorios programados una sola vez.
- Restaurar la base de datos al estado de hace 2 horas en staging toma menos de 1 hora y los datos coinciden con las consultas de control.
- En el VPS propio, un despliegue en horario de atención no genera errores en la reserva online (prueba con k6). En el piloto, el corte de madrugada dura menos de 3 minutos.
- Rotar la clave de cifrado deja todas las notas clínicas legibles y ninguna cifrada con la clave retirada.
- Con WhatsApp caído (simulado), una reserva online se completa y la confirmación llega por email en menos de 2 minutos.
