# Actualizar los feriados

**Cuándo:** cada enero, y cuando el Gobierno mueva o agregue un feriado por decreto. En diciembre se carga además el año que falte.

1. Buscar el decreto en la Gaceta Oficial y comparar con lo cargado:
   ```sql
   select fecha, nombre, departamento from feriado where fecha >= date_trunc('year', now()) order by fecha;
   ```
2. Reglas: los nacionales y departamentales que caen en domingo pasan al lunes. Carnaval, Viernes Santo y Corpus Christi cambian de fecha cada año.
3. Crear una migración nueva en `backend/src/main/resources/db/migration/`. Nunca editar una ya aplicada.
   - Para **mover** uno: `update feriado set fecha = … where fecha = … and nombre = …`. Conserva lo que cada clínica marcó.
   - Para **agregar**: `insert into feriado (fecha, nombre, departamento) values …`. `departamento` nulo = nacional.
4. Comprobar en Configuración → Feriados.

Desde M4, si un feriado nuevo cae en un día con citas, hay que avisar a las clínicas: las citas ya dadas no se cancelan solas.
