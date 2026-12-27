# Dar o quitar el acceso de superadministrador

Solo se puede en la base, con el usuario administrador de PostgreSQL. El sistema no tiene permiso para hacerlo (D-48).

## Dar acceso

1. Usa una cuenta **solo para soporte**, que no pertenezca a ninguna clínica. Si no existe, créala:

   ```bash
   docker compose -f docker-compose.prod.yml exec postgres psql -U postgres citas -c \
     "insert into usuario (email, nombre, apellido, email_verificado_en, superadmin)
      values ('soporte@ejemplo.com', 'Nombre', 'Apellido', now(), true)"
   ```

2. En la página de ingreso, usa **Olvidé mi contraseña** con ese correo para elegir una. Hasta entonces nadie puede entrar.
3. Ingresa: se abre **Administración de clínicas**.

## Quitar acceso

```bash
docker compose -f docker-compose.prod.yml exec postgres psql -U postgres citas -c \
  "update usuario set superadmin = false, estado = 'INACTIVO' where email = 'soporte@ejemplo.com'"
```

Pierde el acceso en un minuto como máximo.

## Pendiente antes del lanzamiento

El superadministrador debe usar un segundo factor (USR-06). Hasta entonces, usa una contraseña larga y única, guardada en el gestor de contraseñas.
