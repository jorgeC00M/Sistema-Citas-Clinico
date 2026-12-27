-- Datos ficticios para desarrollo y pruebas (15_PRUEBAS_Y_CALIDAD §3). Nunca se incluyen en la imagen de producción.
-- Todos entran con la contraseña: prueba-local-2027

insert into organizacion (id, nombre, slug, tipo, perfil) values
  ('0a000000-0000-7000-8000-000000000001', 'Dental Sonrisas', 'dental-sonrisas', 'CLINICA', 'ODONTOLOGICO'),
  ('0b000000-0000-7000-8000-000000000001', 'Consultorio Dr. López', 'dr-lopez', 'CONSULTORIO', 'MEDICO')
on conflict (id) do nothing;

insert into usuario (id, email, nombre, apellido, password_hash, email_verificado_en)
select id::uuid, email, nombre, apellido, '$argon2id$v=19$m=19456,t=2,p=1$tDWZTV1AkRaZE3ax+8/hwA$E+jbiHJIfngwi96XnkcbQwrFw0Sa4mI6DRkqpkXaMR8', now()
from (values
  ('0c000000-0000-7000-8000-000000000001', 'pedro@sonrisas.test', 'Pedro', 'Salinas'),
  ('0c000000-0000-7000-8000-000000000002', 'ana@sonrisas.test',   'Ana',   'Rojas'),
  ('0c000000-0000-7000-8000-000000000003', 'luis@sonrisas.test',  'Luis',  'Vargas'),
  ('0c000000-0000-7000-8000-000000000004', 'carla@sonrisas.test', 'Carla', 'Quispe'),
  ('0c000000-0000-7000-8000-000000000005', 'mario@drlopez.test',  'Mario', 'López'),
  ('0c000000-0000-7000-8000-000000000009', 'soporte@prollajta.test', 'Sofía', 'Soporte')
) as u (id, email, nombre, apellido)
on conflict (id) do nothing;

update usuario set superadmin = true where email = 'soporte@prollajta.test';

update organizacion set especialidad = 'ODONTOLOGIA_GENERAL', ciudad = 'Cochabamba', telefono = '+59144000001',
  email = 'pedro@sonrisas.test', modulos = '{ODONTOGRAMA}', datos_completados_en = now()
where slug = 'dental-sonrisas' and email is null;
update organizacion set especialidad = 'MEDICINA_GENERAL', ciudad = 'Cochabamba', telefono = '+59144000002',
  email = 'mario@drlopez.test', datos_completados_en = now()
where slug = 'dr-lopez' and email is null;

-- membresia tiene FORCE RLS: también aquí hay que indicar la clínica.
select set_config('app.organizacion_id', '0a000000-0000-7000-8000-000000000001', true);
insert into membresia (usuario_id, organizacion_id, roles, estado) values
  ('0c000000-0000-7000-8000-000000000001', ctx_organizacion(), '{ADMIN}', 'ACTIVO'),
  ('0c000000-0000-7000-8000-000000000002', ctx_organizacion(), '{PROFESIONAL}', 'ACTIVO'),
  ('0c000000-0000-7000-8000-000000000003', ctx_organizacion(), '{PROFESIONAL}', 'ACTIVO'),
  ('0c000000-0000-7000-8000-000000000004', ctx_organizacion(), '{RECEPCION}', 'ACTIVO')
on conflict (usuario_id, organizacion_id) do nothing;
insert into configuracion_organizacion (organizacion_id) values (ctx_organizacion()) on conflict do nothing;
insert into suscripcion (organizacion_id, plan, periodo, estado, inicio, fin)
values (ctx_organizacion(), 'CLINICA', 'MENSUAL', 'VIGENTE', now(), now() + interval '1 year') on conflict do nothing;

-- Agenda de la clínica A
insert into sede (id, organizacion_id, nombre, ciudad)
select '0a000000-0000-7000-8000-0000000000a1', ctx_organizacion(), 'Sede principal', 'Cochabamba'
where not exists (select 1 from sede where organizacion_id = ctx_organizacion());
update sede set direccion = 'Av. Ballivián 123', referencia = 'Frente a la plaza Colón', departamento = 'COCHABAMBA',
  latitud = -17.388000, longitud = -66.156000 where organizacion_id = ctx_organizacion() and direccion is null;
insert into profesional (id, organizacion_id, usuario_id, nombre_publico, slug) values
  (uuidv7(), ctx_organizacion(), '0c000000-0000-7000-8000-000000000002', 'Ana Rojas', 'ana-rojas'),
  (uuidv7(), ctx_organizacion(), '0c000000-0000-7000-8000-000000000003', 'Luis Vargas', 'luis-vargas')
on conflict do nothing;
update profesional set titulo = 'Dra.', especialidades = '{ODONTOLOGIA_GENERAL}', matricula = 'O-1234'
where organizacion_id = ctx_organizacion() and usuario_id = '0c000000-0000-7000-8000-000000000002' and especialidades = '{}';
update profesional set titulo = 'Dr.', especialidades = '{ENDODONCIA}', color = '#1d4ed8'
where organizacion_id = ctx_organizacion() and usuario_id = '0c000000-0000-7000-8000-000000000003' and especialidades = '{}';
insert into servicio (id, organizacion_id, nombre, categoria, duracion_min, buffer_despues_min, precio_centavos, requiere_aprobacion) values
  ('0a000000-0000-7000-8000-0000000000b1', ctx_organizacion(), 'Limpieza', 'Prevención', 45, 10, 20000, null),
  ('0a000000-0000-7000-8000-0000000000b2', ctx_organizacion(), 'Endodoncia', 'Tratamientos', 90, 0, 80000, null),
  ('0a000000-0000-7000-8000-0000000000b3', ctx_organizacion(), 'Consulta', 'Consultas', 30, 0, 10000, true)
on conflict do nothing;
insert into servicio_profesional (organizacion_id, servicio_id, profesional_id)
select ctx_organizacion(), s.id, p.id from servicio s cross join profesional p
where s.organizacion_id = ctx_organizacion() and p.organizacion_id = ctx_organizacion()
  and s.id::text like '0a000000-0000-7000-8000-0000000000b%' and p.usuario_id is not null
  and not exists (select 1 from servicio_profesional where organizacion_id = ctx_organizacion())
on conflict do nothing;
with nuevos as (
  insert into horario (id, organizacion_id, profesional_id, desde)
  select uuidv7(), ctx_organizacion(), p.id, '2027-01-01' from profesional p
  where p.organizacion_id = ctx_organizacion() and p.usuario_id in ('0c000000-0000-7000-8000-000000000002', '0c000000-0000-7000-8000-000000000003')
    and not exists (select 1 from horario h where h.profesional_id = p.id)
  returning id)
insert into horario_bloque (id, organizacion_id, horario_id, sede_id, dia, inicio, fin)
select uuidv7(), ctx_organizacion(), n.id, (select id from sede where organizacion_id = ctx_organizacion() order by creado_en limit 1), d, h.inicio, h.fin
from nuevos n cross join generate_series(1, 5) d cross join (values (time '09:00', time '13:00'), (time '15:00', time '19:00')) as h (inicio, fin);
insert into excepcion_horario (id, organizacion_id, profesional_id, tipo, inicio, fin, motivo)
select '0a000000-0000-7000-8000-0000000000c1', ctx_organizacion(), id, 'BLOQUEO', '2027-03-15 00:00-04', '2027-03-20 00:00-04', 'Vacaciones'
from profesional where organizacion_id = ctx_organizacion() and usuario_id = '0c000000-0000-7000-8000-000000000002'
on conflict do nothing;

select set_config('app.organizacion_id', '0b000000-0000-7000-8000-000000000001', true);
insert into membresia (usuario_id, organizacion_id, roles, estado) values
  ('0c000000-0000-7000-8000-000000000005', ctx_organizacion(), '{ADMIN,PROFESIONAL}', 'ACTIVO'),
  ('0c000000-0000-7000-8000-000000000003', ctx_organizacion(), '{PROFESIONAL}', 'ACTIVO')
on conflict (usuario_id, organizacion_id) do nothing;
insert into configuracion_organizacion (organizacion_id) values (ctx_organizacion()) on conflict do nothing;
insert into suscripcion (organizacion_id, plan, periodo, estado, inicio, fin)
values (ctx_organizacion(), 'CLINICA', 'MENSUAL', 'VIGENTE', now(), now() + interval '1 year') on conflict do nothing;

-- Agenda de la clínica B
insert into sede (id, organizacion_id, nombre, ciudad)
select '0b000000-0000-7000-8000-0000000000a1', ctx_organizacion(), 'Sede principal', 'Cochabamba'
where not exists (select 1 from sede where organizacion_id = ctx_organizacion());
update sede set direccion = 'Calle España 456', departamento = 'COCHABAMBA' where organizacion_id = ctx_organizacion() and direccion is null;
insert into profesional (id, organizacion_id, usuario_id, nombre_publico, slug) values
  (uuidv7(), ctx_organizacion(), '0c000000-0000-7000-8000-000000000005', 'Mario López', 'mario-lopez'),
  (uuidv7(), ctx_organizacion(), '0c000000-0000-7000-8000-000000000003', 'Luis Vargas', 'luis-vargas')
on conflict do nothing;
update profesional set titulo = 'Dr.', especialidades = '{MEDICINA_GENERAL}' where organizacion_id = ctx_organizacion() and especialidades = '{}';
insert into servicio (id, organizacion_id, nombre, categoria, duracion_min, precio_centavos) values
  ('0b000000-0000-7000-8000-0000000000b1', ctx_organizacion(), 'Consulta general', 'Consultas', 20, 15000)
on conflict do nothing;
insert into servicio_profesional (organizacion_id, servicio_id, profesional_id)
select ctx_organizacion(), '0b000000-0000-7000-8000-0000000000b1', id from profesional
where organizacion_id = ctx_organizacion() and usuario_id is not null
  and not exists (select 1 from servicio_profesional where organizacion_id = ctx_organizacion())
on conflict do nothing;
with nuevo as (
  insert into horario (id, organizacion_id, profesional_id, desde)
  select uuidv7(), ctx_organizacion(), p.id, '2027-01-01' from profesional p
  where p.organizacion_id = ctx_organizacion() and p.usuario_id = '0c000000-0000-7000-8000-000000000005'
    and not exists (select 1 from horario h where h.profesional_id = p.id)
  returning id)
insert into horario_bloque (id, organizacion_id, horario_id, sede_id, dia, inicio, fin)
select uuidv7(), ctx_organizacion(), n.id, (select id from sede where organizacion_id = ctx_organizacion() order by creado_en limit 1), d, '14:00', '18:00'
from nuevo n cross join generate_series(1, 5) d;
