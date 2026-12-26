# 10 — Pagos y caja

Adelantos al reservar (QR), cobros en el consultorio, caja diaria y reportes de ingresos.

Prefijo de requisitos: **PAG**.

> Alcance: el sistema **registra** cobros y emite **recibos internos**. La **factura electrónica** (SIAT – Impuestos Nacionales) queda para M8 mediante integración con un proveedor autorizado (ver `12_DECISIONES_Y_PENDIENTES`).

---

## En breve

| | |
|---|---|
| **Qué resuelve** | Adelantos con QR, cobros, recibos y caja |
| **Módulo de código** | `pagos` (reglas) y `pasarela` (conexión) |
| **Depende de** | Pacientes, Plataforma |
| **En el MVP (M0–M6)** | Nada: empieza en M7 |
| **Después** | PAG-01 a 10, 12 a 18 y 20 en M7; comisiones y paquetes en M8 (PAG-19, 11) |
| **Lo que no puede fallar** | Un pago nunca se pierde ni se registra dos veces |

---

## 1. Por qué adelantos

Cobrar un adelanto al reservar es la medida más efectiva para reducir inasistencias en servicios largos o caros (endodoncia, primera consulta de especialista, sesiones de psicología). En Bolivia, el pago por **QR interbancario** está muy extendido (su uso creció más de 4.700 % en menos de tres años, según el BCB), lo que permite cobrar desde cualquier app bancaria sin tarjetas.

El adelanto es **opcional y configurable** por servicio y por regla de inasistencias (PAC-09); muchos profesionales no querrán usarlo al inicio.

## 2. Modelo de datos

```
metodo_pago_organizacion
  id, organizacion_id, tipo (QR_PASARELA|QR_ESTATICO|EFECTIVO|TARJETA_POS|TRANSFERENCIA|OTRO),
  nombre, activo, configuracion (jsonb: credenciales de pasarela cifradas, imagen del QR estático,
  datos de cuenta para transferencia)

cobro                            -- intención de pago ligada a una cita o paciente
  id, organizacion_id, paciente_id, cita_id, profesional_id, servicio_id (solo referencias), tipo (ADELANTO|CONSULTA|SALDO|PAQUETE|OTRO),
  monto_centavos, moneda, estado (PENDIENTE|PAGADO_PARCIAL|PAGADO|VENCIDO|ANULADO|REEMBOLSADO_PARCIAL|REEMBOLSADO),
  vence_en, conciliar_hasta, creado_por

pago                             -- dinero efectivamente recibido
  id, organizacion_id, cobro_id, metodo, monto_centavos, referencia_externa (id transacción
  pasarela/banco), comprobante_url, estado (EN_VERIFICACION|CONFIRMADO|RECHAZADO|ANULADO),
  anulado_por, anulado_en, motivo_anulacion,
  recibido_por (usuario o PASARELA), caja_sesion_id, profesional_id, recibo_numero, creado_en

reembolso
  id, pago_id, monto_centavos, motivo, metodo, referencia, autorizado_por, creado_en

credito_paciente                 -- saldo a favor (adelanto no reembolsado aplicable a otra cita)
  id, organizacion_id, paciente_id, monto_centavos, origen_pago_id, vence_en

movimiento_credito               -- el saldo es la suma de sus movimientos; nunca baja de 0
  id, organizacion_id, credito_id, tipo (ALTA|USO|DEVOLUCION|VENCIMIENTO|REEMBOLSO), monto_centavos (con signo),
  cobro_id, creado_en

caja_sesion
  id, organizacion_id, sede_id, abierta_por, abierta_en, monto_inicial_centavos,
  cerrada_por, cerrada_en, monto_contado_centavos, diferencia_centavos, observaciones

movimiento_caja                  -- ingresos/egresos de efectivo que no son pagos de pacientes
  id, caja_sesion_id, tipo (INGRESO|EGRESO), concepto, monto_centavos, usuario_id, creado_en

comision_profesional (plan Clínica)
  profesional_id, servicio_id (null = todos), tipo (PORCENTAJE|MONTO_FIJO), valor
```

### Quién decide si algo está pagado

Un solo sentido, para que nunca se contradigan (D-41): **pago → cobro → cita**.

- El **pago** es el hecho real.
- El estado del **cobro** se calcula con sus pagos `CONFIRMADO`, los créditos usados y los reembolsos, en la misma transacción. Nadie lo edita a mano.
- `cita.pago_estado` es una copia que Agenda actualiza al recibir `PagoConfirmado`, `PagoAnulado` o `CobroVencido`, preguntando a Pagos el valor actual.

| Cobro: desde | Hacia | Cuándo |
|---|---|---|
| `PENDIENTE` · `PAGADO_PARCIAL` | `PAGADO_PARCIAL` · `PAGADO` | Se confirma un pago por una parte · por el total |
| `PENDIENTE` | `VENCIDO` | Vence el plazo del adelanto |
| `VENCIDO` · `ANULADO` | `PAGADO` | Se detecta un pago tardío de un QR ya emitido (PAG-02) |
| `PENDIENTE` | `ANULADO` | El personal lo anula, o se cancela la cita |
| `PAGADO` · `PAGADO_PARCIAL` | `PENDIENTE` · `PAGADO_PARCIAL` | Se anula un pago (PAG-15) |
| `PAGADO` · `PAGADO_PARCIAL` | `REEMBOLSADO_PARCIAL` · `REEMBOLSADO` | Se devuelve una parte · todo |
| `REEMBOLSADO_PARCIAL` | `REEMBOLSADO` | Se devuelve el resto |

## 3. Adelantos con QR

### Proveedor
**PAG-01** Interfaz `ProveedorPagos` con implementaciones intercambiables:

```
crearCobroQR(monto, referencia, venceEn) → { qrImagen, qrTexto, idExterno }
consultarEstado(idExterno) → PAGADO | PENDIENTE | VENCIDO
validarWebhook(cabeceras, cuerpo) → evento
reembolsar(idExterno, monto)  (si el proveedor lo permite)
```

Implementaciones previstas:
1. **`QR_PASARELA`**: pasarela boliviana con QR dinámico y confirmación automática por webhook (candidatos: Libélula, otras pasarelas o API de QR de un banco; ver pendiente P-03).
2. **`QR_ESTATICO`** (sin integración; es la primera que se construye, en M7): la organización sube la imagen del QR de su cuenta bancaria; el paciente paga, **sube la captura del comprobante** y la cita queda `RETENIDA → PENDIENTE` (`pendiente_de = VERIFICACION_PAGO`) hasta que recepción verifica el pago en su banca y lo confirma. Más trabajo manual pero sin costo ni trámite con pasarela. **El comprobante se acepta hasta 24 h después** de vencer la retención, con el mismo enlace: el pago queda `EN_VERIFICACION` y, si es válido, recepción elige entre crear una cita nueva, dejarlo como crédito o devolverlo.
3. **`SIMULADO`** para desarrollo y pruebas.

### Flujo con pasarela
0. Si el servicio también requiere aprobación, este flujo empieza **después** de aprobar, con la cita `PENDIENTE` de `ADELANTO` (`06_AGENDA_CITAS` §3).
1. El paciente completa sus datos → la retención pasa a `ADELANTO` (15 min) y Agenda pide a Pagos un `cobro` ADELANTO `PENDIENTE`.
2. API crea el QR en la pasarela con `referencia = cobro.id` y vencimiento = 2 min antes del fin de la retención, para dar tiempo a que llegue la confirmación.
3. La página muestra el QR y consulta el estado cada 3 s (y escucha evento en tiempo real).
4. Webhook de la pasarela → validar firma → `pago CONFIRMADO` → `cobro PAGADO` → cita `CONFIRMADA` → notificación `ADELANTO_RECIBIDO` + `CITA_CONFIRMADA`.
5. Si vence sin pago → cita `EXPIRADA`, cobro `VENCIDO`, horario liberado.
6. Si el webhook llega **después** de que la retención expiró (pago tardío): si el horario sigue libre, se crea una cita nueva `CONFIRMADA` con los mismos datos y el pago aplicado; si no, el pago queda como `credito_paciente` y se avisa al paciente y a recepción para elegir otro horario o reembolsar.

- **PAG-02** Conciliación: una tarea consulta `consultarEstado` por si se pierde un webhook, **también después de vencer el QR**: cada 5 min mientras está vigente y durante la primera hora posterior, y luego cada hora hasta `conciliar_hasta` (24 h después de vencer). Si aparece pagado, el cobro pasa a `PAGADO`, aunque estuviera `VENCIDO` o `ANULADO`, y se aplica el pago tardío (paso 6).
- **PAG-03** Idempotencia: el mismo `idExterno` nunca genera dos pagos.
- **PAG-04** Comisión de la pasarela visible en reportes (ingreso bruto, comisión, neto).
- **PAG-05** Los fondos van **directo a la cuenta de la organización** (el sistema no custodia dinero). La organización configura sus credenciales de pasarela o su QR estático.

### Política de cancelación con adelanto
**PAG-06** Configurable por organización:

| Situación | Por defecto |
|---|---|
| Paciente cancela con ≥ `cancelacion_minima_horas` | El adelanto queda como **crédito** para otra cita (90 días); reembolso solo a pedido y manual |
| Paciente cancela fuera de plazo o no asiste | El adelanto **no se devuelve** (se aplica como cargo por inasistencia) |
| Cancela el consultorio | Crédito o reembolso completo, a elección del paciente |
| Reprograma dentro del plazo | El adelanto pasa a la nueva cita |
| El personal corrige `NO_ASISTIO` a `ATENDIDA` (AGE-20) | El cargo por inasistencia se revierte y el adelanto se descuenta de la consulta |
| El personal corrige `ATENDIDA` a `NO_ASISTIO` | El adelanto se aplica como cargo por inasistencia |

**Uso del crédito**: puede gastarse en varias veces; lo que sobra sigue disponible. Si se cancela a tiempo la cita donde se usó, el importe vuelve al mismo crédito con su **fecha de vencimiento original**, y como mínimo 7 días para usarlo. Al vencer, el saldo restante queda como movimiento `VENCIMIENTO`.

El texto de la política se muestra **antes de pagar** y en la confirmación, y el paciente lo acepta explícitamente.

## 4. Cobros en el consultorio

- **PAG-07** Desde la cita (Agenda entrega a Pagos el precio, el profesional y el servicio; Pagos no consulta la agenda) (panel lateral o al terminar la atención): botón **Cobrar** con el precio de la cita menos adelantos y créditos; permite cambiar el monto (descuento con motivo), dividir en varios métodos (ej. parte efectivo, parte QR) y registrar pago parcial (queda saldo pendiente visible en la ficha).
- **PAG-08** Cobro con QR presencial: muestra un QR dinámico en la pantalla de recepción o en el celular del profesional (si hay pasarela) o el QR estático + confirmación manual.
- **PAG-09** Recibo interno numerado (`R-2026-000045`) en PDF (tamaño carta o ticket 80 mm) y envío por WhatsApp/email. Leyenda "Este documento no es una factura" mientras no exista integración SIAT.
- **PAG-10** Cobros sin cita (venta de un producto, certificado, saldo antiguo) asociados al paciente.
- **PAG-11** Paquetes / planes de tratamiento (M8): cobro total o por cuotas de un plan de tratamiento odontológico; cada sesión descuenta del paquete.

## 5. Caja

- **PAG-12** Apertura de caja por sede y usuario con monto inicial de efectivo. Sin caja abierta se pueden registrar pagos QR/transferencia, pero no efectivo (configurable para consultorios pequeños que no usan caja: modo "sin caja").
- **PAG-13** Pantalla de caja del día: lista de pagos por método, totales, egresos (ej. compra de insumos), adelantos QR recibidos online.
- **PAG-14** Cierre con arqueo: el usuario cuenta el efectivo; el sistema calcula la diferencia y exige observación si no es cero. El cierre genera un PDF y queda inmutable (anulaciones posteriores requieren `caja.anular_movimiento` y crean un movimiento inverso, nunca se edita el original).
- **PAG-15** Anular un pago: solo `ADMIN`, con motivo, auditado; si fue por pasarela, intenta el reembolso o lo marca para reembolso manual. El pago pasa a `ANULADO`, el estado del cobro se recalcula y se emite `PagoAnulado`. Anular un pago no cancela la cita: recepción decide.

## 6. Reportes financieros

- **PAG-16** Ingresos por día/semana/mes, por profesional, por servicio, por método de pago, por sede.
- **PAG-17** Cuentas por cobrar: citas atendidas con saldo pendiente.
- **PAG-18** Adelantos: cobrados, aplicados, convertidos en crédito, retenidos por inasistencia (muestra cuánto dinero se "recuperó" de inasistencias).
- **PAG-19** Comisiones por profesional (plan Clínica): base cobrada × regla de comisión, liquidación por período exportable a Excel.
- **PAG-20** Exportación contable en Excel/CSV.

## 7. Seguridad

- Credenciales de pasarela cifradas (TRV-09); nunca se muestran completas después de guardarlas.
- Webhooks de pago con verificación de firma y lista blanca de IP si el proveedor la publica.
- El sistema **no almacena** datos de tarjetas (si en el futuro se aceptan tarjetas, será con página alojada de la pasarela).
- Toda operación de dinero queda en auditoría (TRV-15).

## 8. Endpoints principales

| Método | Ruta | Permiso |
|---|---|---|
| GET/POST | `/metodos-pago` | `configuracion.organizacion` |
| POST | `/citas/:id/cobro` (lo atiende Agenda y llama a Pagos) | `caja.cobrar` |
| POST | `/cobros` (sin cita), `/cobros/:id/pagos` | `caja.cobrar` |
| POST | `/pagos/:id/anular`, `/pagos/:id/reembolsar` | `caja.anular_movimiento` |
| POST | `/pagos/:id/verificar` (QR estático) | `caja.cobrar` |
| GET | `/pagos/:id/recibo.pdf` | `caja.cobrar` |
| POST | `/caja/abrir`, `/caja/:id/cerrar`, `/caja/:id/movimientos` | `caja.abrir_cerrar` |
| GET | `/caja/actual`, `/reportes/ingresos` | según rol |
| POST | `/publico/cobros/:id/comprobante` | paciente que hizo la reserva, hasta 24 h después de vencer |
| POST | `/webhooks/pagos/:proveedor` | firma del proveedor |

## 9. Criterios de aceptación clave

- Un paciente que paga el QR del adelanto ve "¡Pago recibido! Tu cita está confirmada" en < 10 s tras la notificación de la pasarela, sin recargar.
- Un webhook perdido se recupera por conciliación en ≤ 5 min, aunque el pago se haya hecho en el último minuto del QR.
- Un crédito de Bs 100 usado en un cobro de Bs 60 deja Bs 40 disponibles.
- Anular el único pago de un cobro lo devuelve a `PENDIENTE` y la agenda lo muestra sin pagar.
- Un pago tardío sobre un horario ya tomado genera crédito y aviso; nunca dos citas en el mismo horario.
- El cierre de caja con diferencia exige observación y el PDF del cierre no cambia aunque luego se anule un pago.
