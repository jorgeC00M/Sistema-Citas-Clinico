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

select set_config('app.organizacion_id', '0b000000-0000-7000-8000-000000000001', true);
insert into membresia (usuario_id, organizacion_id, roles, estado) values
  ('0c000000-0000-7000-8000-000000000005', ctx_organizacion(), '{ADMIN,PROFESIONAL}', 'ACTIVO'),
  ('0c000000-0000-7000-8000-000000000003', ctx_organizacion(), '{PROFESIONAL}', 'ACTIVO')
on conflict (usuario_id, organizacion_id) do nothing;
insert into configuracion_organizacion (organizacion_id) values (ctx_organizacion()) on conflict do nothing;
insert into suscripcion (organizacion_id, plan, periodo, estado, inicio, fin)
values (ctx_organizacion(), 'PROFESIONAL', 'MENSUAL', 'VIGENTE', now(), now() + interval '1 year') on conflict do nothing;
