# Plan del sistema de reservas de citas para profesionales de la salud

**Nombre provisional:** ProLlajta Citas
**Para:** médicos, odontólogos, psicólogos, nutricionistas, fisioterapeutas y otros profesionales de la salud, en consultorios individuales y clínicas.
**Mercado inicial:** Cochabamba, Bolivia.
**Fecha del plan:** 20/12/2026 · **Última actualización:** 22/12/2026

## Qué resuelve

1. **Inasistencias**: recordatorios por WhatsApp con botón de confirmar, adelanto por QR opcional y lista de espera que vuelve a llenar los horarios que se liberan.
2. **Carga de llamadas y mensajes**: el paciente reserva, reprograma o cancela solo, las 24 horas, desde el celular y sin crear cuenta.
3. **Desorden administrativo**: agenda, ficha básica del paciente, cobros y caja en un mismo lugar.

## Tecnologías

| Parte | Elección |
|---|---|
| Tipo de sistema | **Web**, instalable como PWA |
| Backend | **Java 25 + Spring Boot 4 + Spring Modulith** |
| Frontend | **React con Next.js** + TypeScript |
| Base de datos | **PostgreSQL**, una sola base compartida (multi-tenant) con aislamiento por fila |
| Servidor | Docker. Piloto en el VPS actual (1 vCPU, 4 GB) con 1 o 2 clínicas; **VPS propio** (2 vCPU, 8 GB) antes del primer cliente que pague |

Los motivos están en las decisiones D-24 a D-37 de [12_DECISIONES_Y_PENDIENTES](12_DECISIONES_Y_PENDIENTES.md).

## Documentos

| Archivo | Contenido |
|---|---|
| [00_ARQUITECTURA_DOCKER](00_ARQUITECTURA_DOCKER.md) | Stack, contenedores, perfiles de servidor, crecimiento, respaldos, CI/CD, metas de rendimiento |
| [01_TRANSVERSAL](01_TRANSVERSAL.md) | Multi-organización, convenciones de API, fechas y dinero, seguridad, privacidad, auditoría, definición de terminado |
| [02_PLATAFORMA](02_PLATAFORMA.md) | Registro, asistente inicial, planes y precios, suscripciones, superadmin, módulos médico y odontológico, modalidades de venta |
| [03_USUARIOS_PERMISOS](03_USUARIOS_PERMISOS.md) | Roles, autenticación, OTP del paciente, invitaciones, matriz de permisos |
| [04_PROFESIONALES_SERVICIOS](04_PROFESIONALES_SERVICIOS.md) | Profesionales, sedes, recursos, servicios, horarios, excepciones, feriados |
| [05_PACIENTES_FICHA](05_PACIENTES_FICHA.md) | Registro y deduplicación de pacientes, inasistencias, ficha clínica, recall, odontograma |
| [06_AGENDA_CITAS](06_AGENDA_CITAS.md) | **Núcleo**: motor de disponibilidad, estados de la cita, anti doble reserva, lista de espera |
| [07_PANEL_OPERADOR](07_PANEL_OPERADOR.md) | Pantallas de recepción, profesional y administrador; usabilidad; reportes |
| [08_RESERVA_ONLINE](08_RESERVA_ONLINE.md) | Página pública, flujo de reserva del paciente, gestión de la cita, widget, bot de WhatsApp |
| [09_NOTIFICACIONES_RECORDATORIOS](09_NOTIFICACIONES_RECORDATORIOS.md) | WhatsApp/email, eventos, recordatorios con botones, webhooks, tareas en segundo plano |
| [10_PAGOS_CAJA](10_PAGOS_CAJA.md) | Adelantos con QR, política de cancelación, cobros, recibos, caja, reportes de ingresos |
| [11_PLAN_CONSTRUCCION_MODULAR](11_PLAN_CONSTRUCCION_MODULAR.md) | Orden por módulos M0 a M8, cómo cerrar cada uno, pruebas E2E, plan piloto |
| [12_DECISIONES_Y_PENDIENTES](12_DECISIONES_Y_PENDIENTES.md) | Decisiones tomadas, preguntas abiertas, riesgos, fuera de alcance |
| [13_MATRIZ_COBERTURA](13_MATRIZ_COBERTURA.md) | Necesidades → requisitos → paso de construcción; ideas tomadas de otros sistemas; roles × módulos |
| [14_ROBUSTEZ_Y_OPERACION](14_ROBUSTEZ_Y_OPERACION.md) | Registro de eventos, RLS seguro, rotación de claves, respaldos continuos, despliegues, WhatsApp de respaldo, alertas, pruebas de carga y fallas, soporte, aspectos legales |
| [15_PRUEBAS_Y_CALIDAD](15_PRUEBAS_Y_CALIDAD.md) | Cómo se comunican y prueban los módulos, datos ficticios, casos de prueba, flujo manual para buscar bugs, condiciones para publicar |

## Código

En construcción: M0 (base, login y aislamiento). Para levantarlo en tu PC, sigue [docs/desarrollo.md](docs/desarrollo.md).

## Cómo leerlo

Cada documento empieza con un resumen **En breve**. Si es tu primera lectura, basta con esos resúmenes.

- **Para entender el producto**: README → 02 → 08 → 06 → 07.
- **Para empezar a programar**: 00 → 01 → 14 → 11 (M0) → el documento del módulo que toca.
- **Para probar**: 15 (§5 para el flujo manual y §4 para los casos).
- **Antes de cada módulo**: revisar en 12 los pendientes que lo bloquean.

Cada requisito tiene un identificador con el prefijo de su módulo (`TRV`, `PLT`, `USR`, `PRO`, `PAC`, `AGE`, `OPE`, `RES`, `NOT`, `PAG`, `ROB`). Los pasos de construcción, las tareas del tablero y la matriz de cobertura usan esos mismos identificadores.

## Orden de construcción

| Etapa | Pasos | Resultado |
|---|---|---|
| MVP | **M0** Base → **M1** Plataforma y usuarios → **M2** Profesionales y horarios → **M3** Pacientes y ficha → **M4** Agenda y panel → **M5** Reserva online → **M6** Notificaciones | **Piloto**, empezando con 1 o 2 clínicas |
| Comercial | **M7** Pagos y caja | **Lanzamiento** en VPS propio |
| Crecimiento | **M8** Ampliaciones, una por una | Lista de espera, bot, odontograma, directorio, factura y otras |

## Glosario

| Término | Significado |
|---|---|
| Organización | Consultorio o clínica que contrata el sistema (el "cliente" del SaaS) |
| Sede | Lugar físico donde se atiende |
| Recurso | Sala, sillón dental o equipo que una cita necesita |
| Servicio | Tipo de atención que se puede reservar (duración y precio) |
| Slot / horario | Hora de inicio que se ofrece al paciente |
| Buffer | Minutos de preparación o limpieza antes o después de un servicio |
| Retención | Bloqueo temporal de un horario mientras el paciente termina de reservar o pagar |
| Sobreturno | Cita agendada a propósito encima de otra |
| Recall | Aviso al paciente para su control periódico (ej. limpieza cada 6 meses) |
| OTP | Código de un solo uso enviado al teléfono para verificarlo |
| RLS | Row Level Security: filtro por organización aplicado por la propia base de datos |
| SIAT | Sistema de facturación electrónica de Impuestos Nacionales de Bolivia |
| Outbox | Tabla donde se guardan los eventos junto con el cambio que los origina, para publicarlos después sin perderlos |
| RPO / RTO | Cuántos datos se pueden perder como máximo / cuánto se tarda en volver a funcionar tras un desastre |
| Blue/green | Desplegar la versión nueva al lado de la anterior y cambiar el tráfico cuando está lista |
| Circuit breaker | Mecanismo que deja de llamar a un proveedor que falla y usa una alternativa |
