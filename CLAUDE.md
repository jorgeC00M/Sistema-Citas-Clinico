# Sistema Clínico

SaaS web de reservas de citas para clínicas médicas y odontológicas. Una sola base PostgreSQL para todos los clientes, aislados por `organizacion_id`.

**Estado:** M0, M1 y M2 construidos y con pruebas automáticas en verde; falta su cierre (flujo manual de los tres juntos, prototipo con usuarios ROB-33 y pendientes del dueño: P-07, P-14, P-20). Próximo paso: M3. Actualizar esta línea al cerrar cada módulo.

Cómo levantarlo, probarlo y dónde va cada cosa: `docs/desarrollo.md`.

## Stack

- Backend: Java 25, Spring Boot 4, Spring Modulith, Flyway, db-scheduler
- Frontend: Next.js (React, TypeScript). Solo interfaz, sin lógica de negocio
- Base de datos: PostgreSQL con RLS
- Sin Redis, MinIO ni Keycloak (motivos en `12_DECISIONES_Y_PENDIENTES.md`)

## Orden de construcción

Se construye por módulos. No empezar uno sin cerrar el anterior. El detalle está en `11_PLAN_CONSTRUCCION_MODULAR.md` §3.

| Paso | Qué se construye | Leer antes |
|---|---|---|
| M0 | Base: proyecto, Docker, CI, login, aislamiento entre clínicas | 00, 01, 03, 14 §1 y §2 |
| M1 | Plataforma y usuarios | 02, 03 |
| M2 | Profesionales, servicios y horarios | 04 |
| M3 | Pacientes y ficha clínica | 05 |
| M4 | Agenda y panel (primero el motor de disponibilidad) | 06, 07 |
| M5 | Reserva online | 08 |
| M6 | Notificaciones | 09, 14 §4 |
| — | **Piloto con 1 o 2 clínicas** | 11 §5 y §6 |
| M7 | Pagos y caja | 10 |
| — | **Lanzamiento** en VPS propio | 14 |
| M8 | Ampliaciones, de una en una | 11 §3 |

De cada módulo se construye solo lo del MVP, marcado en su resumen "En breve". Lo que un módulo necesita de otro que aún no existe se simula: en M4, Pagos responde "sin adelanto".

## Cómo construir cada módulo

1. Leer sus documentos y los pendientes que lo bloquean (`12` §2).
2. Base de datos → backend → pruebas → pantalla, en ese orden.
3. Escribir sus casos (`15_PRUEBAS_Y_CALIDAD.md` §8). Los de módulos anteriores deben seguir pasando.
4. Hacer el flujo manual (`15` §5) y corregir los bugs.
5. Cerrarlo con la lista de `11` §2, marcar `13_MATRIZ_COBERTURA.md` y actualizar **Estado**.

## Reglas que no se rompen

- Toda tabla de negocio lleva `organizacion_id` y RLS. Todo endpoint tiene una prueba que intenta leer datos de otra clínica y recibe 404.
- Los módulos solo dependen de los permitidos en `00` §3. Sin ciclos.
- La doble reserva se impide en PostgreSQL con `EXCLUDE`, no solo en el código.
- Los estados de la cita cambian solo según la tabla de `06` §3.
- Nunca datos clínicos, teléfonos ni códigos en logs, eventos o mensajes. En mensajes al paciente, solo los datos de la cita.
- Dinero en centavos enteros. Fechas en UTC, mostradas en la zona de la sede.
- WhatsApp, email y pagos reales nunca se usan en desarrollo ni en pruebas.
- No agregar funciones fuera del módulo en curso. Si el plan es ambiguo o se contradice, preguntar antes de programar.
- Las decisiones nuevas se registran en `12_DECISIONES_Y_PENDIENTES.md`.
