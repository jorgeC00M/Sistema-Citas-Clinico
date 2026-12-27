# 12 — Decisiones y pendientes

> **En breve:** §1 explica por qué se eligió cada cosa, §2 lista lo que falta responder y §3 los riesgos. Las decisiones vigentes de tecnología son D-24 a D-37; las reglas de estados, D-38 a D-43; las de M0, D-44 a D-46.

Registro de decisiones tomadas (con su motivo) y de preguntas abiertas que hay que resolver antes del paso indicado.

---

## 1. Decisiones tomadas

| ID | Decisión | Motivo | Alternativas descartadas |
|---|---|---|---|
| D-01 | *(Reemplazada por D-24)* **TypeScript en todo el stack** (NestJS + Next.js) | Un solo lenguaje, tipos y validaciones compartidas entre front y back | Laravel + Vue (válido si el equipo domina PHP; cambiar aquí si es el caso) |
| D-02 | **Monolito modular** en un solo backend | Equipo pequeño; menos infraestructura | Microservicios |
| D-03 | **PostgreSQL** con una base compartida + `organizacion_id` + RLS | Aislamiento fuerte sin el costo de una BD por cliente | Esquema por cliente; BD por cliente |
| D-04 | La doble reserva se evita con **restricción `EXCLUDE` en la BD** | Es la única garantía real ante concurrencia | Bloqueos en la aplicación o en Redis únicamente |
| D-05 | **El paciente no necesita cuenta**; se identifica por teléfono + OTP | Menos fricción; es como reserva la gente por WhatsApp hoy | Registro obligatorio |
| D-06 | **WhatsApp como canal principal** de recordatorios | Canal preferido en Latinoamérica y Bolivia | Solo SMS (más caro, menos leído) |
| D-07 | **PWA** en lugar de app nativa al inicio | Un solo código; instalable; sin tiendas | React Native / Flutter |
| D-08 | Fechas en UTC en BD, cálculo en zona de la sede (`America/La_Paz`) | Correcto si en el futuro hay sedes en otros países | Guardar hora local |
| D-09 | Dinero en centavos enteros, moneda BOB por defecto | Sin errores de redondeo | `float` / `decimal` sin moneda |
| D-10 | El sistema **no custodia dinero**: los pagos van directo a la cuenta de cada organización | Evita regulación de intermediario financiero (ASFI) | Cobrar y luego liquidar a los profesionales |
| D-11 | Adelanto con **QR estático + comprobante** primero (M7); pasarela automática después | Permite usar adelantos sin esperar contratos con pasarela | Esperar a la pasarela |
| D-12 | El ADMIN **no** ve notas clínicas por defecto | Confidencialidad (Ley 3131); confianza de los profesionales | Acceso total del dueño |
| D-13 | Notas clínicas firmadas son inmutables (solo adendas) | Integridad del expediente | Edición libre |
| D-14 | Bot de WhatsApp **sin IA generativa** en la primera versión | Predecible; sin riesgo de que responda temas médicos | Chatbot con LLM desde el inicio |
| D-15 | Recibo interno, **sin factura electrónica** hasta M8 | La integración SIAT es compleja; muchos profesionales facturan por su cuenta | SIAT en el MVP |
| D-16 | Mapas con **OpenStreetMap/Leaflet** y enlaces a Google Maps/Waze | Sin costo por uso | Google Maps embebido |
| D-17 | Primer mercado: **Cochabamba**, luego La Paz y Santa Cruz | Cercanía para piloto y soporte | Lanzamiento nacional |
| D-18 | **Outbox transaccional** para todos los eventos de dominio | Ningún recordatorio ni efecto se pierde si Redis o el worker fallan | Publicar en Redis directamente desde el endpoint |
| D-19 | *(Herramienta reemplazada por D-30; el RPO se mantiene)* **pgBackRest con archivado WAL** desde el primer día (RPO ≤ 5 min) | Datos clínicos: perder un día no es aceptable | Solo `pg_dump` diario |
| D-20 | *(Ajustada por D-31)* **Despliegue blue/green** y migraciones *expand/contract* | Actualizar en horario de atención sin cortar reservas | `docker compose up -d` con corte breve |
| D-21 | **Llavero de claves versionado** para el cifrado de campos | Permite rotar claves sin perder datos | Clave única fija |
| D-22 | *(Ajustada por D-27: ya no hay Redis)* **Fuente de verdad de las notificaciones en PostgreSQL**; Redis solo como cola | Redis puede perder datos; la BD tiene respaldo | Confiar solo en los trabajos programados de BullMQ |
| D-23 | Monitoreo y página de estado **en un servidor distinto** al de producción | Si cae producción, el monitoreo sigue avisando | Todo en el mismo VPS |
| D-24 | **Java 25 + Spring Boot 4 + Spring Modulith** en el backend. *Reemplaza a D-01 (21/12/2026)* | Conocimiento de Java; módulos verificables; buena base para vender a clínicas | NestJS, Laravel, .NET |
| D-25 | **React con Next.js** en el frontend, solo como interfaz (21/12/2026) | Página pública rápida y con vista previa en WhatsApp; más componentes y desarrolladores | Angular (válido si el equipo ya lo domina); React con Vite |
| D-26 | **Sistema web instalable como PWA**, sin escritorio (21/12/2026) | Los pacientes reservan por internet; una sola actualización para todos | Aplicación de escritorio |
| D-27 | **Sin Redis**: tareas en PostgreSQL con db-scheduler; caché y límites en memoria (21/12/2026) | Menos memoria y menos piezas; basta con una instancia | Redis o Valkey desde el inicio |
| D-28 | **Archivos en S3 externo**, sin MinIO (21/12/2026) | MinIO comunitario quedó en mantenimiento y sin binarios; libera el VPS | MinIO; SeaweedFS (solo para sistema instalado) |
| D-29 | **Login propio con Spring Security**; Keycloak solo si un cliente pide SSO (21/12/2026) | Keycloak agregaría entre 0,7 y 1 GB de memoria | Keycloak desde el inicio |
| D-30 | **WAL-G** para respaldos continuos. *Reemplaza la herramienta de D-19 (21/12/2026)* | pgBackRest fue archivado en abril de 2026 y su continuidad es dudosa | pgBackRest; Barman (requiere servidor aparte) |
| D-31 | **Perfil piloto** en el VPS actual con corte breve; **blue/green** al pasar al VPS propio. *Ajusta D-20 (21/12/2026)* | Con 1 vCPU y 4 GB compartidos no caben dos copias del sistema | Blue/green desde el piloto |
| D-32 | **VPS propio antes del primer cliente que pague** (21/12/2026) | Aísla los datos clínicos de otros proyectos y da margen de CPU | Seguir en el VPS compartido |
| D-33 | **Un solo código** para SaaS, instancia dedicada y sistema instalado (21/12/2026) | Una copia por cliente sería imposible de mantener | Versión distinta por cliente |
| D-34 | **Solo licencias permisivas** en lo que se entregue a clientes (21/12/2026) | Permite vender el sistema instalado sin conflictos; revisión legal antes de la primera venta | Componentes AGPL |
| D-35 | **Dependencias entre módulos en un solo sentido**, con llamadas hacia abajo y eventos hacia arriba (21/12/2026) | Elimina los ciclos Agenda–Pacientes y Agenda–Pagos; cada módulo se prueba por separado | Módulos que se llaman entre sí |
| D-36 | **La retención se guarda como cita `RETENIDA`**, sin paciente hasta completar los datos; un pago tardío crea una cita nueva (21/12/2026) | La misma restricción de la base protege citas y retenciones; no se reabren estados finales | Tabla aparte de retenciones; reactivar citas expiradas |
| D-37 | **Construcción por módulos** (M0 a M8), con el piloto después de M6, en lugar de sprints (22/12/2026) | Cada módulo se termina y prueba antes de seguir; los bugs se ubican más fácil; no depende de plazos fijos | Sprints de 2 semanas; construir cada módulo completo antes del piloto |
| D-38 | **Reglas para todo cambio de estado**: toda espera tiene plazo, todo cierre automático se puede corregir, cada dato tiene un dueño y se revisa el estado actual antes de actuar (26/12/2026) | La revisión de los 27 diagramas encontró 32 puntos de fallo, casi todos por una de estas cuatro causas | Resolver cada caso por separado |
| D-39 | **7 días para corregir** entre `ATENDIDA` y `NO_ASISTIO`; el cierre automático nunca firma notas (26/12/2026) | Un olvido de recepción dejaba una falta o una atención falsa para siempre | Estados finales sin corrección; cierre solo manual |
| D-40 | **Aprobar primero y cobrar después**, y plazo de 24 h para responder solicitudes (26/12/2026) | Evita devolver dinero de solicitudes rechazadas y avisar al paciente cuando ya está en la puerta | Cobrar al solicitar; esperar hasta la hora de la cita |
| D-41 | **El pago manda**: el cobro se calcula y la cita guarda una copia; el crédito se lleva por movimientos (26/12/2026) | Tres estados independientes podían contradecirse y el sobrante de un crédito se perdía | Editar cada estado por separado |
| D-42 | **La organización y la suscripción guardan cosas distintas**: si puede operar, y qué plan tiene (26/12/2026) | La prueba y su vencimiento estaban en dos lugares | Un solo estado que mezcle ambos |
| D-43 | **Con el número de WhatsApp compartido, se pregunta al paciente a qué clínica escribe** cuando no se sabe (26/12/2026) | Mostrar un mensaje a la clínica equivocada podría exponer datos de salud | Enviarlo a la última clínica; mostrarlo a todas |
| D-44 | **El refresh token es un valor aleatorio** guardado como hash, en lugar de un JWT con su propio secreto (26/12/2026) | Se puede revocar al instante y hay un secreto menos que cuidar. Detalle en `docs/adr/0003` | Refresh token JWT |
| D-45 | **Respaldos cifrados con clave pública (OpenPGP)**; la privada nunca está en el servidor (26/12/2026) | Quien entre al servidor no puede leer respaldos anteriores | Una sola clave simétrica en el servidor |
| D-46 | **Los detalles técnicos van en `docs/adr/`**; aquí queda solo la decisión (26/12/2026) | ROB-35, sin alargar este documento | Todo en un solo lugar |
| D-47 | **Logos y comprobantes se guardan en PostgreSQL** (hasta 5 MB) mientras no exista el almacenamiento de archivos de M3 (27/12/2026) | Son pocos y pequeños, quedan aislados por RLS y entran en los respaldos sin otro servicio que pagar | Adelantar a M1 el almacenamiento S3 |
| D-48 | **El superadministrador se asigna solo en la base**, y el sistema no tiene permiso para hacerlo (27/12/2026) | Ni un error ni una cuenta robada pueden crear otro superadministrador | Pantalla para nombrarlos |
| D-49 | **El acceso de soporte y el de una clínica nunca se mezclan**: el superadmin entra sin clínica activa (27/12/2026) | Cada acción queda claramente como de soporte en la auditoría de la clínica | Un token con ambos permisos |
| D-50 | **Las clínicas prueban el plan Clínica**; los consultorios, el Profesional (27/12/2026) | Con el Profesional solo cabe un profesional y no podrían probar el sistema con su equipo | Prueba del plan Profesional para todos |
| D-51 | **El perfil profesional es independiente de la cuenta**: se crea al invitar y el límite del plan cuenta perfiles activos (27/12/2026) | Se prepara el horario antes de que la persona acepte, y quien no usa el sistema también cuenta | Crear el perfil al aceptar la invitación |
| D-52 | **Cada horario vale desde una fecha hasta que empieza el siguiente** (27/12/2026) | No pueden quedar huecos ni horarios cruzados entre fechas | Guardar inicio y fin en cada bloque |
| D-53 | **Los feriados se cargan por migración**, con los que caen en domingo ya pasados al lunes; se revisan cada enero (27/12/2026) | El Gobierno mueve algunos por decreto cada año; una lista revisada es más segura que un cálculo | Calcularlos con una fórmula |

> Para cambiar una decisión, agregar una fila nueva "D-xx reemplaza a D-yy" con fecha y motivo; no borrar la anterior.

## 2. Pendientes (requieren respuesta)

| ID | Pregunta | Quién decide | Necesario antes de | Opciones / notas |
|---|---|---|---|---|
| P-01 | **Nombre comercial y dominio** definitivos | Dueño del producto | M5 (página pública) | "ProLlajta Citas" es provisional. Verificar dominio `.bo` y `.com`, y redes |
| P-02 | **Precios de los planes** en Bs | Dueño del producto | Piloto | Validar en entrevistas y piloto; propuesta en `02_PLATAFORMA` §3. Faltan el precio anual (sin él solo se vende por mes) y cómo cobrar los Bs 60 por profesional extra (hoy el máximo es 5) |
| P-03 | **Pasarela de pago QR** | Dueño + técnico | M7 | Comparar Libélula, otras pasarelas y APIs QR de bancos: comisión, requisitos para el comercio (NIT, cuenta), webhooks, reembolsos, tiempo de alta |
| P-04 | **WhatsApp**: Meta directo o proveedor (BSP) | Técnico | M6 (iniciar el trámite en M0) | Requiere cuenta de empresa verificada en Meta (Business Manager), número dedicado, plantillas aprobadas. Calcular costo por mensaje *utility* y *authentication* para Bolivia |
| P-05 | **VPS propio de producción** (2 vCPU, 8 GB o más) | Dueño + técnico | Lanzamiento, o antes del primer cliente que pague | El piloto usa el VPS actual (1 vCPU, 4 GB). Comparar ampliar el plan actual con otros proveedores. Considerar latencia desde Bolivia y dónde se guardan datos de salud |
| P-06 | **Factura electrónica SIAT** | Dueño | M8-I | ¿Integrar con un proveedor autorizado? ¿Facturar también la suscripción de la plataforma? |
| P-07 | **Plazo de conservación** de la historia clínica y **si los datos de salud pueden alojarse fuera de Bolivia** | Asesor legal | M0 (alojamiento) / M3 (plazo) | Confirmar con la norma técnica del expediente clínico del Ministerio de Salud; afecta la decisión de hosting P-05 (ROB-31) |
| P-08 | Estado del **anteproyecto de ley de protección de datos** (AGETIC 2024) | Asesor legal | Lanzamiento | Ajustar política de privacidad y consentimientos si se aprueba |
| P-09 | **Política de privacidad y términos** (texto legal) | Asesor legal | M5 | Plantilla base para organizaciones + términos de la plataforma |
| P-10 | ¿Integración con **CNS / seguros**? | Dueño | M8 | Probablemente fuera de alcance; solo registrar el seguro como texto |
| P-11 | ¿**Número de WhatsApp propio** por organización desde el inicio? | Dueño | M8-B | MVP con número compartido (NOT-15) |
| P-12 | ¿Marcado automático de NO_ASISTIO activado por defecto? | Piloto | M4 | Depende de si los consultorios usan check-in |
| P-13 | ¿Qué especialidades priorizar en las plantillas clínicas de M8? | Piloto | M8-E | Odontología primero (más demanda de odontograma) |
| P-14 | Equipo y dedicación real (n.º de desarrolladores, horas, experiencia en Java y React) | Dueño | M0 | Sirve para estimar las fechas de `11_PLAN_CONSTRUCCION_MODULAR` |
| P-15 | ¿Diseño visual (logo, paleta) propio o con diseñador? | Dueño | M4 | Necesario para pantallas finales |
| P-16 | **Número de WhatsApp de respaldo**: segundo número y su verificación | Dueño + técnico | M6 | Requisito ROB-14 |
| P-17 | **Servicios externos** de disponibilidad y de errores | Técnico | Piloto | Considerar que no salgan datos personales |
| P-18 | **Quién recibe las alertas críticas** fuera de horario y cómo (llamada, WhatsApp, app) | Dueño | Piloto | Necesario para cumplir los tiempos de respuesta de las incidencias críticas (ROB-29) |
| P-19 | **Texto del contrato de encargo de tratamiento** | Asesor legal | Piloto | ROB-30 |
| P-20 | **Segundo proveedor** para respaldos externos y réplica futura | Técnico | M0 | Distinto al del VPS y al de los archivos (ROB-07, ROB-12) |
| P-21 | **Calendario con columnas por profesional** | Técnico | M4 | Esa vista de FullCalendar es de pago (*Premium*). Opciones: comprar la licencia, usar react-big-calendar (MIT) o empezar con la agenda de un profesional a la vez |
| P-22 | **Memoria disponible en el VPS actual** con los otros proyectos funcionando | Dueño | Piloto | Ejecutar `free -h` y ver *available*: se necesitan 2 GB |
| P-24 | **Confirmar los feriados de 2027** cuando salga el decreto del año, y repetirlo cada enero | Técnico | Piloto | `infra/runbooks/feriados.md`. Ya están cargados 2027 y 2028 |
| P-25 | **Imágenes del mapa**: el servidor gratuito de OpenStreetMap es solo para poco uso | Técnico | Lanzamiento | Alcanza para el piloto. Con más clínicas, contratar un proveedor de mapas |
| P-23 | ¿Son adecuados los plazos propuestos? 7 días para corregir, 24 h para responder, 3 h antes de la cita, 24 h para el comprobante | Dueño + piloto | Piloto | Son valores iniciales. Los dos de respuesta ya son configurables por clínica (`02` §5) |

## 3. Riesgos

| ID | Riesgo | Prob. | Impacto | Mitigación |
|---|---|---|---|---|
| R-01 | Meta tarda o rechaza la verificación de empresa / plantillas | Media | Alto | Iniciar trámite en M0; tener email como canal de respaldo; plantillas sobrias tipo *utility* |
| R-02 | Profesionales no adoptan la reserva online (prefieren WhatsApp personal) | Media | Alto | QR imprimible, texto para respuesta automática de WhatsApp Business, bot de WhatsApp en M8, mostrar en reportes las reservas hechas fuera de horario |
| R-03 | Pacientes mayores con dificultad para reservar online | Alta | Medio | Recepción sigue agendando por el panel; flujo simple; botón de WhatsApp siempre visible |
| R-04 | Costo de WhatsApp mayor al previsto | Media | Medio | Cupos por plan, email de respaldo, medir costo por cita en reportes del superadmin |
| R-05 | Fuga de datos clínicos | Baja | Muy alto | RLS, cifrado de campos, auditoría de lecturas, pruebas de aislamiento, revisión de seguridad antes del lanzamiento |
| R-06 | Pasarela QR sin webhooks confiables | Media | Medio | Conciliación periódica (PAG-02) y modo QR estático |
| R-07 | Alcance demasiado grande para el equipo | Alta | Alto | Respetar el MVP (M0–M6); todo lo demás se prioriza con datos del piloto |
| R-08 | Competidores extranjeros bajan precios o entran a Bolivia | Baja | Medio | Ventaja local: QR, Bs, soporte por WhatsApp, feriados y CI bolivianos |
| R-09 | Meta baja la calidad o bloquea el número compartido de WhatsApp | Media | Alto | ROB-13..15: monitoreo diario, número de respaldo, límites de frecuencia, cambio automático a email |
| R-10 | Pérdida o filtración de la clave de cifrado | Baja | Muy alto | ROB-04..06: llavero versionado, rotación, copia custodiada por dos personas |
| R-11 | Caída total del servidor o del proveedor de hosting | Baja | Alto | ROB-07, ROB-11, ROB-12: WAL en otro proveedor, plan de recuperación con simulacros, réplica para el lanzamiento |
| R-12 | Eventos perdidos (recordatorios que no salen sin que nadie lo note) | Media | Alto | ROB-01, ROB-02, ROB-16: outbox, idempotencia, alerta de recordatorios vencidos |
| R-13 | Una sola persona conoce el sistema | Alta | Alto | ROB-35: ADR, revisión de código, dos personas con acceso, guía de arranque |
| R-14 | El VPS compartido se queda sin CPU o memoria por otro proyecto | Alta | Alto | Límites por contenedor, swap, compilar fuera, máximo 1–2 clínicas, D-32 |
| R-15 | Un ataque a otro proyecto del VPS alcanza los datos clínicos | Media | Muy alto | Red y usuario propios, PostgreSQL sin puerto público, campos cifrados, VPS propio antes de cobrar |
| R-16 | Error de programación mezcla datos de dos clientes | Media | Muy alto | ROB-03: filtro en el backend, RLS con `FORCE`, contexto explícito en tareas y caché, pruebas de aislamiento |
| R-17 | Versiones de Spring Boot o Next.js quedan sin soporte | Media | Medio | Calendario de actualizaciones (`00` §12) |

## 4. Fuera de alcance (por ahora)

- Hospitalización, internación, farmacia, inventario de insumos, laboratorio.
- Historia clínica completa de nivel hospitalario e interoperabilidad (HL7/FHIR).
- Recetas con firma digital oficial.
- Telemedicina con grabación.
- Pagos con tarjeta en línea (por ahora solo QR).
- App nativa en tiendas.
