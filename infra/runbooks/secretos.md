# Secretos y claves

## Qué hay y quién lo tiene

| Secreto | Dónde vive | Si se pierde | Si se filtra |
|---|---|---|---|
| Claves de datos (`DATA_ENCRYPTION_KEYS`) | Servidor + copia fuera | **Se pierden las fichas clínicas para siempre** | Rotar (ROB-05) |
| Clave privada de respaldos | **Solo fuera del servidor** | Los respaldos no se pueden abrir | Crear otra y hacer un respaldo completo |
| `JWT_ACCESS_SECRET` | Servidor | Se crea otra; todos renuevan su sesión solos | Cambiarla de inmediato |
| Contraseñas de la base, SMTP y almacenamiento | Servidor | Se crean otras | Cambiarlas de inmediato |

**Copia fuera del servidor (ROB-06):** gestor de contraseñas de la empresa y un USB cifrado en sobre sellado, accesibles por **dos personas**. Nunca junto a los respaldos.

## Guardarlos cifrados con sops (ROB-36)

Una sola vez, en tu PC:

```bash
age-keygen -o clave-age.txt        # guárdala fuera del repositorio; muestra la clave pública "age1..."
```

Para cada archivo (`.env.api`, `.env.postgres`, `.env.migrar`), según `infra/.env.example`:

```bash
sops encrypt --age age1TU_CLAVE_PUBLICA --input-type dotenv --output-type dotenv .env.api > .env.api.cifrado
```

En el servidor, con la clave en `/root/.config/sops/age/keys.txt` (permisos 600):

```bash
umask 077
sops decrypt --input-type dotenv --output-type dotenv .env.api.cifrado > .env.api
```

Se cambian cada 12 meses y cuando alguien deja el equipo.
