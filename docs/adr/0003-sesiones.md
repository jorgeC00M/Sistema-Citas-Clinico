# 0003 — Sesiones

**Fecha:** 26/12/2026 · **Estado:** vigente · **Requisitos:** USR-01 a USR-05

- `sesion` es un dispositivo; `sesion_token`, cada refresh token que tuvo. Toda rotación bloquea primero la sesión, para que un token robado y el legítimo no se crucen.
- El refresh token es un valor aleatorio de 256 bits, no un JWT. Se guarda solo su hash. Por eso no hace falta `JWT_REFRESH_SECRET`.
- Una sesión dura 30 días como máximo y vence tras 12 h sin uso.
- Cada petición comprueba sesión, usuario y permisos con una caché en memoria. **Todo cambio en ellos debe llamar a `EstadoAcceso.olvidar`**; si se olvida, el cambio tarda hasta 1 minuto.
- Con una segunda instancia de la API, esa caché tendrá que compartirse (`00` §5).
- Cada pestaña recuerda su clínica y la pide al renovar. Así, cambiar de clínica en una no mueve a las demás.
- Una cuenta bloqueada recibe el mismo mensaje que una inexistente. El dueño se entera por correo.
