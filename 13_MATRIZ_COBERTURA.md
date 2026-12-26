# 13 — Matriz de cobertura

> **En breve:** sirve para comprobar que nada quedó sin asignar. Para programar no hace falta leerla completa; para ver qué toca en cada paso, usa §3.

Sirve para comprobar tres cosas (incluye los requisitos de robustez `ROB` de `14_ROBUSTEZ_Y_OPERACION`):
1. Cada necesidad detectada en la investigación tiene requisitos que la resuelven.
2. Cada requisito está asignado a un paso de construcción (M0 a M8).
3. Lo que se tomó de cada sistema de referencia está incluido.

Estado: ⬜ pendiente · 🟨 en curso · ✅ hecho. Se actualiza al cerrar cada módulo.

---

## 1. Necesidades de la investigación → requisitos

### Profesionales y consultorios

| # | Necesidad detectada | Requisitos | Paso | Estado |
|---|---|---|---|---|
| N-01 | Bajar las **inasistencias** (principal pérdida de ingresos) | NOT-03..06, AGE-20, PAC-08..10, PAG-06, AGE-22..26 | M3, M4, M6, M7, M8 | ⬜ |
| N-02 | Dejar de **atender llamadas y WhatsApp** solo para agendar | RES-01..13, RES-17, RES-21..22 | M5, M7, M8 | ⬜ |
| N-03 | **Recuperar huecos** que deja una cancelación | AGE-22..26, AGE-17 | M8 | ⬜ |
| N-04 | Agenda vinculada a la **ficha del paciente** (alergias, antecedentes) | PAC-07, PAC-11..13, OPE-05, AGE-21 | M3, M4 | ⬜ |
| N-05 | Ver y gestionar la **agenda desde el celular** | TRV-16, OPE-02 (vista celular), OPE-14 | M1, M4, Lanzamiento | ⬜ |
| N-06 | Sistema **fácil de aprender** para la secretaria | OPE-10, OPE-11, OPE-15, OPE-16, PLT-03 | M1, M2, M4, M5, Lanzamiento | ⬜ |
| N-07 | **Estabilidad y soporte** cercano (queja frecuente sobre otros sistemas) | `00` §8–§11, TRV-02, NOT-08, PAG-02; soporte por WhatsApp (`02` §3) | M0, M6, Piloto | 🟨 |
| N-08 | **Precio accesible** en bolivianos, sin permanencia | `02` §3, PLT-08, PLT-10 | M1, Lanzamiento | ⬜ |
| N-09 | **Privacidad** de datos médicos | TRV-09..14, USR-14..16, D-12, D-13 | M3, M4, M5 | ⬜ |
| N-10 | **Cobrar adelanto** en servicios largos o a pacientes que faltan | PAG-01..06, PRO-10, PAC-09, RES-07 | M3, M7 | ⬜ |
| N-11 | **Control de caja e ingresos** | PAG-07..20, OPE-07 | M7, M8 | ⬜ |
| N-12 | Saber **cómo va el consultorio** (ocupación, faltas, ingresos) | OPE-08, PAG-16..19, PLT-14 | Piloto, M7, Lanzamiento, M8 | ⬜ |
| N-13 | Funciones propias de **odontología** (odontograma, plan de tratamiento, controles) | PAC-18..23, PAG-11 | M8 | ⬜ |
| N-14 | Pacientes de **urgencia / sobreturnos** | AGE-09, AGE-08 | M4 | ⬜ |
| N-15 | **Vacaciones e imprevistos** sin caos | PRO-16, PRO-19, AGE-17, OPE-01 (retraso) | M2, M4, M8 | ⬜ |
| N-16 | **Varios profesionales, sedes y recursos** (clínicas) | PRO-05..06, USR-11..16, AGE-01 (cualquier profesional), PAG-19 | M1, M2, M3, M4, M8 | ⬜ |
| N-17 | **No pagar mensajes** que no se leen | NOT-01, NOT-09, NOT-13, PLT-09 | M6 | ⬜ |
| N-18 | No perder el **descanso** respondiendo mensajes de noche | RES-01..13 (24/7 sin intervención), NOT-05, RES-21 | M5, M6, M7, M8 | ⬜ |

### Pacientes

| # | Necesidad detectada | Requisitos | Paso | Estado |
|---|---|---|---|---|
| N-20 | Reservar **a cualquier hora** sin llamar | RES-01..10 | M5, M7 | ⬜ |
| N-21 | Hacerlo por **WhatsApp** | NOT-06, RES-21..22 | M6, M8 | ⬜ |
| N-22 | **No crear cuenta** ni recordar contraseñas | USR-08..09, D-05 | M5 | ⬜ |
| N-23 | Recibir **recordatorios** | NOT-03..05 | M6 | ⬜ |
| N-24 | **Reprogramar o cancelar** fácilmente | RES-11..13, AGE-15, NOT-06 | M5, M6 | ⬜ |
| N-25 | Ver **precio, dirección, cómo llegar e instrucciones** antes de ir | RES-08, RES-14..15, PRO-05, PRO-12 | M2, M5 | ⬜ |
| N-26 | Reservar **para un familiar** (hijos, padres) | PAC-04..05, RES-05 | M3, M5 | ⬜ |
| N-27 | Ser avisado si **se libera un horario antes** | AGE-22..25 | M8 | ⬜ |
| N-28 | Elegir profesional con **información confiable** | RES-15, RES-19..20 | M5, M8 | ⬜ |
| N-29 | Pagar con lo que ya usa (**QR** de su banco) | PAG-01, RES-07 | M7 | ⬜ |

### Contexto boliviano

| # | Necesidad | Requisitos | Paso | Estado |
|---|---|---|---|---|
| N-30 | Documento **CI con complemento y expedido** | `01` §2, PAC-01 | M3 | ⬜ |
| N-31 | **Feriados** nacionales y departamentales | PRO-17, PLT-15 | M2, Lanzamiento | ⬜ |
| N-32 | Teléfonos **+591**, moneda **Bs**, zona `America/La_Paz` | `01` §2, D-08, D-09 | M0 | ⬜ |
| N-33 | Pago por **QR interbancario** | PAG-01..05, D-11 | M7 | ⬜ |
| N-34 | Confidencialidad del **expediente clínico** (Ley 3131) | TRV-13, PAC-13, D-12, D-13, P-07 | M3 | ⬜ |
| N-35 | Conexiones lentas y celulares de gama media | `00` §10, RES (criterios de rendimiento), TRV-16 | M5 | ⬜ |

### Robustez y operación

| # | Necesidad | Requisitos | Paso | Estado |
|---|---|---|---|---|
| N-40 | Ningún evento ni recordatorio se pierde por fallas | ROB-01, ROB-02, ROB-20, NOT-03 | M4, M6 | ⬜ |
| N-41 | Aislamiento real entre organizaciones bajo concurrencia | TRV-01, TRV-02, ROB-03 | M0 | ⬜ |
| N-42 | Poder rotar claves de cifrado y no perderlas | TRV-09, ROB-04..06 | M0, M3, Lanzamiento | ⬜ |
| N-43 | Perder como máximo minutos de datos y recuperarse en horas | ROB-07, ROB-08, ROB-11, ROB-12 | M0, Piloto, Lanzamiento | ⬜ |
| N-44 | Actualizar sin cortar el servicio | ROB-09, ROB-10 | M0, Lanzamiento | ⬜ |
| N-45 | No depender de un solo número de WhatsApp ni de un proveedor caído | ROB-13..15, ROB-37 | M6 | ⬜ |
| N-46 | Enterarse de los problemas antes que el cliente | ROB-16, ROB-17, ROB-21, ROB-25, ROB-26 | M4, M6, Piloto, Lanzamiento | ⬜ |
| N-47 | Probar el sistema bajo carga, fallas y casos aleatorios | ROB-18..21 | M4, M6, Piloto, Lanzamiento | ⬜ |
| N-48 | Auditoría confiable y protección contra abuso y ataques | ROB-22, ROB-23, ROB-36, ROB-38, ROB-39 | M0, M3, M5, Lanzamiento | ⬜ |
| N-49 | Rendimiento sostenido con años de datos | ROB-24, ROB-25 | M4, Lanzamiento | ⬜ |
| N-50 | Dar soporte y resolver incidentes rápido | ROB-27..29 | Piloto, Lanzamiento | ⬜ |
| N-51 | Respaldo legal frente a clínicas y pacientes | ROB-30..32 | M0, M3, Piloto | ⬜ |
| N-52 | Diseñar con usuarios reales y medir el uso | ROB-33, ROB-34 | M2, M5 | ⬜ |
| N-53 | Que el proyecto no dependa de una sola persona | ROB-35 | M0 | ⬜ |
| N-54 | Que ningún proceso quede atascado y que todo cierre automático se pueda corregir | `01` §6 ter, AGE-06, AGE-14, AGE-20, NOT-06, NOT-08, PAG-02, PLT-08, ROB-01, D-38 a D-43 | M1, M3 a M7 | ⬜ |

### Modelo de negocio

| # | Necesidad | Requisitos | Paso | Estado |
|---|---|---|---|---|
| N-60 | Varios clientes en una sola base, cada uno con sus propios usuarios | TRV-01..02, USR-11..16, ROB-03 | M0, M1, M3, M4 | ⬜ |
| N-61 | Servir a clínicas médicas y odontológicas con el mismo sistema | PLT-18 | M1 | ⬜ |
| N-62 | Poder vender el sistema instalado sin mantener otra versión | PLT-19, D-33, D-34 | M8 | ⬜ |
| N-63 | Funcionar en un VPS pequeño durante el piloto | `00` §5, D-27..D-32 | M0, Piloto | ⬜ |

### Calidad

| # | Necesidad | Dónde se resuelve | Paso | Estado |
|---|---|---|---|---|
| N-70 | Probar cada módulo por separado | `00` §3, `15` §2, D-35 | M0 en adelante | ⬜ |
| N-71 | Encontrar y seguir bugs de forma ordenada | `15` §5 y §6 | M0 en adelante | ⬜ |

## 2. Sistemas de referencia → qué se toma

| Sistema | Idea tomada | Requisitos |
|---|---|---|
| Zocdoc | Lista de espera automática al cancelarse una cita; límite a pacientes que faltan seguido | AGE-22..26, PAC-09 |
| Doctoralia | Perfil público, recordatorios por WhatsApp, opiniones de pacientes (con mejora: no ocultar opiniones negativas) | RES-14..15, NOT-03, RES-20 |
| Doctolib | Motivos/tipos de cita en la agenda personalizada; teleconsulta integrada | PRO-07, AGE-27 |
| Pabau | Adelanto configurable (%, monto fijo o total) por servicio | PRO-10, PAG-06 |
| Salud Digna (México) | Agendar, confirmar y pagar por WhatsApp | NOT-06, RES-21, PAG-01 |
| Medilink | Vistas de agenda por rol (recepción / profesional / clínica) | OPE-01..02, USR-16 |
| Dentalink | Odontograma y periodontograma (periodontograma queda para después de M8-D) | PAC-21..23 |
| AgendaPro | Cada profesional configura su horario desde la app; ficha con imágenes | PRO-13, PAC-15 |
| Reservo (lo que falta) | Su punto débil, no tener app, se cubre con la PWA | OPE-14, D-07 |
| Open Dental / Curve (quejas) | Curva de aprendizaje alta → recorrido guiado y diseño simple | OPE-15, N-06 |

## 3. Requisitos por paso (resumen)

| Paso | Requisitos |
|---|---|
| M0 | TRV-01..08, TRV-15, USR-01..05, ROB-03, ROB-04, ROB-06, ROB-07, ROB-10, ROB-31, ROB-35, ROB-36, ROB-38 |
| M1 | PLT-01..08, PLT-11, PLT-12, PLT-18, USR-11..13, OPE-09, TRV-16 |
| M2 | PLT-03, PLT-15, PRO-01..05, PRO-07..09, PRO-11..19, ROB-33 |
| M3 | PAC-01..13, PAC-15, OPE-04, USR-14, USR-15, TRV-09, TRV-10, TRV-12..14, ROB-22, ROB-32 |
| M4 | AGE-01..09, AGE-12..14, AGE-16, AGE-18..21, OPE-01..03, OPE-05, OPE-10, OPE-11, USR-16, ROB-01, ROB-02, ROB-18, ROB-25 |
| M5 | RES-01..06, RES-08..18, AGE-11, AGE-15, USR-08, USR-09, PLT-03, TRV-11, TRV-17, ROB-23, ROB-34 |
| M6 | NOT-01..15, OPE-12, PLT-09, ROB-13..15, ROB-20, ROB-21, ROB-37 |
| Piloto | OPE-08, ROB-08, ROB-11, ROB-16, ROB-17, ROB-19, ROB-27, ROB-28, ROB-30 |
| M7 | PAG-01..10, PAG-12..18, PAG-20, PRO-10, RES-07, PAC-09, OPE-07 |
| Lanzamiento | PLT-10, PLT-13..17, USR-06, USR-07, OPE-13..16, PAC-16, PAC-17, ROB-05, ROB-09, ROB-12, ROB-19, ROB-24, ROB-26, ROB-29, ROB-39 |
| M8 | AGE-10, AGE-17, AGE-22..27, PAC-14, PAC-18..23, PRO-06, PAG-11, PAG-19, OPE-06, RES-19..23, USR-10, PLT-19, NOT-15, SIAT (P-06) |

Un requisito aparece en más de un paso cuando se construye por partes (`11_PLAN_CONSTRUCCION_MODULAR` §3 lo aclara).

Totales: TRV 17 · PLT 19 · USR 16 · PRO 19 · PAC 23 · AGE 27 · OPE 16 · RES 23 · NOT 15 · PAG 20 · ROB 39 = **234 requisitos**.

### Casos de prueba por necesidad

| Tema | Necesidades | Casos (`15_PRUEBAS_Y_CALIDAD` §4) |
|---|---|---|
| Aislamiento y permisos | N-09, N-41, N-60 | CP-AIS-01 a 07, CP-PER-01 a 05 |
| Clínica y suscripción | N-54, N-60 | CP-PLA-01 a 03 |
| Disponibilidad y feriados | N-15, N-31 | CP-DIS-01 a 06 |
| Citas | N-01, N-03, N-14, N-54 | CP-CIT-01 a 13 |
| Reserva online | N-02, N-20, N-22, N-24 a N-26 | CP-RES-01 a 13 |
| Recordatorios | N-01, N-23, N-40, N-45, N-54 | CP-NOT-01 a 13 |
| Ficha clínica | N-04, N-34 | CP-FIC-01 a 07 |
| Pagos y caja | N-10, N-11, N-29, N-33, N-54 | CP-PAG-01 a 11 |

## 4. Roles × módulos

| Módulo | Superadmin | Admin | Profesional | Recepción | Paciente |
|---|:-:|:-:|:-:|:-:|:-:|
| 02 Plataforma | ✓ | plan y configuración | — | — | — |
| 03 Usuarios | ✓ (global) | equipo | su perfil | su perfil | OTP / cuenta opcional |
| 04 Profesionales/servicios | catálogos | ✓ | su perfil, horario y servicios | ver | ver público |
| 05 Pacientes | — | datos admin. | ✓ sus pacientes (+ clínica) | datos admin. | sus datos |
| 06 Agenda | — | ✓ | su agenda | agendas asignadas | sus citas |
| 07 Panel | panel propio | ✓ | ✓ | ✓ | — |
| 08 Reserva online | — | configura | configura su perfil | — | ✓ |
| 09 Notificaciones | costos globales | plantillas y reglas | — | ver / responder | recibe y responde |
| 10 Pagos y caja | pagos de suscripción | ✓ | sus ingresos (configurable) | cobrar y caja | paga adelanto |

## 5. Verificación de la matriz

Al cerrar cada módulo:
1. Marcar como ✅ los requisitos terminados (según la definición de terminado de `01_TRANSVERSAL` §10).
2. Comprobar que ninguna necesidad N-xx quede sin requisitos asignados.
3. Si se agrega un requisito nuevo en un documento, agregarlo aquí con su paso.
4. Si el piloto revela una necesidad nueva, agregarla como N-xx con su origen (entrevista, métrica).
5. Antes del piloto, revisar la lista de verificación de robustez de `11_PLAN_CONSTRUCCION_MODULAR` §6.
