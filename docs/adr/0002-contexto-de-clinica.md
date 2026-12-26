# 0002 — Cómo se aísla cada clínica

**Fecha:** 26/12/2026 · **Estado:** vigente · **Requisitos:** TRV-01, TRV-02, ROB-03

1. La clínica activa sale del token y se guarda en un `ScopedValue` de Java. Termina solo con la petición y no pasa a otros hilos.
2. `GestorTransacciones` la envía a PostgreSQL al abrir **cada** transacción. Al terminarla, PostgreSQL la olvida.
3. Las políticas RLS comparan cada fila con ese valor. Sin valor, no hay filas.
4. En tareas, eventos y el login se usa `Transacciones.en(contexto, …)`.

**Si algo se olvida, falla cerrado:** una consulta sin transacción o sin clínica devuelve cero filas, no las de otro.

Lo que recorre todas las clínicas se hace con funciones de base de datos muy concretas, propiedad del rol `citas_sistema`. Ese rol no puede iniciar sesión. Hoy solo existe `limpiar_vencidos()`.

Las migraciones que cambien datos de tablas con RLS deben fijar la clínica con `set_config`, porque `FORCE` también afecta al dueño de las tablas.
