-- M1: planes, suscripciones, configuración de la clínica, invitaciones y superadministrador.

-- ------------------------------------------------------------------ catálogos
create table especialidad (
  codigo text primary key,
  nombre text not null,
  perfil text not null check (perfil in ('MEDICO', 'ODONTOLOGICO', 'OTRO')),
  orden  integer not null
);
insert into especialidad (codigo, nombre, perfil, orden) values
  ('ODONTOLOGIA_GENERAL', 'Odontología general', 'ODONTOLOGICO', 10),
  ('ORTODONCIA', 'Ortodoncia', 'ODONTOLOGICO', 11),
  ('ENDODONCIA', 'Endodoncia', 'ODONTOLOGICO', 12),
  ('ODONTOPEDIATRIA', 'Odontopediatría', 'ODONTOLOGICO', 13),
  ('MEDICINA_GENERAL', 'Medicina general', 'MEDICO', 20),
  ('PEDIATRIA', 'Pediatría', 'MEDICO', 21),
  ('GINECOLOGIA', 'Ginecología y obstetricia', 'MEDICO', 22),
  ('CARDIOLOGIA', 'Cardiología', 'MEDICO', 23),
  ('DERMATOLOGIA', 'Dermatología', 'MEDICO', 24),
  ('OFTALMOLOGIA', 'Oftalmología', 'MEDICO', 25),
  ('TRAUMATOLOGIA', 'Traumatología', 'MEDICO', 26),
  ('MEDICINA_INTERNA', 'Medicina interna', 'MEDICO', 27),
  ('PSICOLOGIA', 'Psicología', 'OTRO', 30),
  ('NUTRICION', 'Nutrición', 'OTRO', 31),
  ('FISIOTERAPIA', 'Fisioterapia', 'OTRO', 32),
  ('OTRA', 'Otra', 'OTRO', 99);

create table plan (
  codigo                  text primary key,
  nombre                  text not null,
  precio_mensual_centavos integer not null check (precio_mensual_centavos >= 0),
  precio_anual_centavos   integer check (precio_anual_centavos > 0),
  max_profesionales       integer,
  max_sedes               integer,
  max_citas_mes           integer,
  max_whatsapp_mes        integer,
  orden                   integer not null
);
comment on table plan is 'Límite nulo = ilimitado. Precio anual nulo = solo se vende por mes. Precios por validar (P-02).';
insert into plan values
  ('GRATIS', 'Gratis', 0, null, 1, 1, 60, 0, 1),
  ('PROFESIONAL', 'Profesional', 12000, null, 1, 2, null, 300, 2),
  ('CLINICA', 'Clínica', 35000, null, 5, null, null, 1500, 3);

create table plan_funcion (
  plan    text not null references plan (codigo),
  funcion text not null check (funcion in ('RESERVA_ONLINE', 'MARCA_PROPIA', 'WHATSAPP', 'PAGOS_QR', 'LISTA_ESPERA',
    'CAJA', 'REPORTES_AVANZADOS', 'RECURSOS', 'MULTISEDE', 'ODONTOGRAMA', 'COMISIONES', 'API_EXTERNA')),
  primary key (plan, funcion)
);
insert into plan_funcion (plan, funcion)
select 'GRATIS', unnest(array['RESERVA_ONLINE', 'CAJA'])
union all
select 'PROFESIONAL', unnest(array['RESERVA_ONLINE', 'CAJA', 'MARCA_PROPIA', 'WHATSAPP', 'PAGOS_QR', 'LISTA_ESPERA',
  'REPORTES_AVANZADOS', 'MULTISEDE', 'ODONTOGRAMA'])
union all
select 'CLINICA', unnest(array['RESERVA_ONLINE', 'CAJA', 'MARCA_PROPIA', 'WHATSAPP', 'PAGOS_QR', 'LISTA_ESPERA',
  'REPORTES_AVANZADOS', 'MULTISEDE', 'ODONTOGRAMA', 'RECURSOS', 'COMISIONES']);

-- -------------------------------------------------------------- organización
alter table organizacion
  add column especialidad         text references especialidad (codigo),
  add column ciudad               text,
  add column telefono             text,
  add column email                text,
  add column nit                  text,
  add column razon_social         text,
  add column modulos              text[] not null default '{}' check (modulos <@ array['ODONTOGRAMA']),
  add column logo_id              uuid,
  add column slug_cambiado_en     timestamptz,
  add column datos_completados_en timestamptz,
  add column version              integer not null default 1;
comment on column organizacion.datos_completados_en is 'Primer paso del asistente inicial (PLT-03). Nulo = pendiente.';

-- Direcciones públicas que dejó de usar: siguen redirigiendo 90 días (PLT-04).
create table slug_anterior (
  slug            citext primary key,
  organizacion_id uuid not null references organizacion (id),
  expira_en       timestamptz not null
);
create index slug_anterior_organizacion on slug_anterior (organizacion_id);

create table configuracion_organizacion (
  organizacion_id              uuid primary key references organizacion (id),
  reserva_online_activa        boolean not null default true,
  anticipacion_minima_min      integer not null default 120 check (anticipacion_minima_min between 0 and 20160),
  anticipacion_maxima_dias     integer not null default 60 check (anticipacion_maxima_dias between 1 and 365),
  intervalo_slots_min          integer not null default 15 check (intervalo_slots_min in (5, 10, 15, 20, 30, 60)),
  requiere_aprobacion          boolean not null default false,
  respuesta_solicitud_horas    integer not null default 24 check (respuesta_solicitud_horas between 1 and 72),
  respuesta_minima_antes_horas integer not null default 3 check (respuesta_minima_antes_horas between 1 and 48),
  cancelacion_minima_horas     integer not null default 12 check (cancelacion_minima_horas between 0 and 168),
  max_reprogramaciones         integer not null default 2 check (max_reprogramaciones between 0 and 10),
  bloqueo_tras_inasistencias   integer not null default 2 check (bloqueo_tras_inasistencias between 1 and 10),
  accion_bloqueo               text not null default 'EXIGIR_ADELANTO' check (accion_bloqueo in ('EXIGIR_ADELANTO', 'BLOQUEAR_ONLINE')),
  formato_hora                 text not null default 'H24' check (formato_hora in ('H24', 'H12')),
  version                      integer not null default 1
);

-- Archivos pequeños: logos y comprobantes. Los adjuntos clínicos irán a un almacenamiento aparte desde M3 (D-47).
create table archivo (
  id              uuid primary key,
  organizacion_id uuid not null references organizacion (id),
  uso             text not null check (uso in ('LOGO', 'COMPROBANTE')),
  tipo            text not null check (tipo in ('image/png', 'image/jpeg', 'image/webp', 'application/pdf')),
  contenido       bytea not null check (octet_length(contenido) <= 5242880),
  creado_en       timestamptz not null default now()
);
create index archivo_organizacion on archivo (organizacion_id);
alter table organizacion add foreign key (logo_id) references archivo (id);

-- --------------------------------------------------------------- suscripción
create table suscripcion (
  organizacion_id uuid primary key references organizacion (id),
  plan            text not null references plan (codigo),
  periodo         text check (periodo in ('MENSUAL', 'ANUAL')),
  estado          text not null check (estado in ('EN_PRUEBA', 'VIGENTE', 'EN_GRACIA', 'GRATIS', 'CANCELADA')),
  inicio          timestamptz not null,
  fin             timestamptz,
  gracia_hasta    timestamptz,
  ultimo_aviso    integer check (ultimo_aviso in (7, 3, 1, 0)),
  check ((estado in ('EN_PRUEBA', 'VIGENTE', 'EN_GRACIA')) = (fin is not null)),
  check ((estado = 'EN_GRACIA') = (gracia_hasta is not null)),
  check (estado <> 'GRATIS' or plan = 'GRATIS')
);
comment on column suscripcion.ultimo_aviso is 'Último aviso de vencimiento enviado, en días restantes. Evita repetirlo.';

create table pago_suscripcion (
  id              uuid primary key,
  organizacion_id uuid not null references organizacion (id),
  plan            text not null references plan (codigo),
  periodo         text not null check (periodo in ('MENSUAL', 'ANUAL')),
  monto_centavos  integer not null check (monto_centavos > 0),
  moneda          char(3) not null default 'BOB',
  metodo          text not null check (metodo in ('QR', 'TRANSFERENCIA')),
  referencia      text,
  comprobante_id  uuid not null references archivo (id),
  estado          text not null default 'PENDIENTE' check (estado in ('PENDIENTE', 'CONFIRMADO', 'RECHAZADO')),
  motivo_rechazo  text,
  resuelto_por    uuid references usuario (id),
  resuelto_en     timestamptz,
  alertado_en     timestamptz,
  creado_en       timestamptz not null,
  check ((estado = 'PENDIENTE') = (resuelto_en is null))
);
create index pago_suscripcion_organizacion on pago_suscripcion (organizacion_id, creado_en desc);
-- Un doble clic no puede registrar dos veces el mismo pago.
create unique index pago_suscripcion_uno_en_revision on pago_suscripcion (organizacion_id) where estado = 'PENDIENTE';

create table uso_mensual (
  organizacion_id   uuid not null references organizacion (id),
  mes               date not null check (extract(day from mes) = 1),
  citas_creadas     integer not null default 0,
  whatsapp_enviados integer not null default 0,
  primary key (organizacion_id, mes)
);

-- ----------------------------------------------------------------- identidad
alter table usuario add column superadmin boolean not null default false;
comment on column usuario.superadmin is 'El sistema no puede cambiarla: se asigna a mano (infra/runbooks/superadmin.md).';

create table verificacion_email (
  token_hash bytea primary key,
  usuario_id uuid not null references usuario (id),
  creado_en  timestamptz not null,
  expira_en  timestamptz not null,
  usado_en   timestamptz
);
create index verificacion_email_usuario on verificacion_email (usuario_id);

create table invitacion (
  id              uuid primary key,
  organizacion_id uuid not null references organizacion (id),
  email           citext not null,
  roles           text[] not null check (cardinality(roles) > 0 and roles <@ array['ADMIN', 'PROFESIONAL', 'RECEPCION']),
  token_hash      bytea not null unique,
  invitado_por    uuid not null references usuario (id),
  creado_en       timestamptz not null,
  expira_en       timestamptz not null,
  aceptada_en     timestamptz,
  anulada_en      timestamptz
);
create unique index invitacion_una_abierta on invitacion (organizacion_id, email) where aceptada_en is null and anulada_en is null;

-- ----------------------------------------------------------------------- RLS
do $$
declare tabla text;
begin
  foreach tabla in array array['slug_anterior', 'configuracion_organizacion', 'archivo', 'suscripcion',
                               'pago_suscripcion', 'uso_mensual', 'invitacion'] loop
    execute format('alter table %I enable row level security', tabla);
    execute format('alter table %I force row level security', tabla);
    execute format('create policy por_organizacion on %I using (organizacion_id = ctx_organizacion()) '
                || 'with check (organizacion_id = ctx_organizacion())', tabla);
  end loop;
end $$;

-- ------------------------------------- funciones que cruzan clínicas (ROB-03)
-- Cada una devuelve lo mínimo. Corren como citas_sistema, que no puede iniciar sesión.
grant select on organizacion, suscripcion, pago_suscripcion, slug_anterior, invitacion, usuario to citas_sistema;
grant delete on slug_anterior, verificacion_email to citas_sistema;
grant select on verificacion_email to citas_sistema;

/* El enlace de una invitación llega sin clínica: solo dice de cuál es. */
create function invitacion_organizacion(hash bytea) returns uuid language sql stable security definer
  set search_path = public, pg_temp as $$
  select organizacion_id from invitacion where token_hash = hash $$;

/* Verdadero si nadie más usa esa dirección pública. */
create function slug_libre(buscado citext, propia uuid) returns boolean language sql stable security definer
  set search_path = public, pg_temp as $$
  select not exists (select 1 from organizacion where slug = buscado and id is distinct from propia)
     and not exists (select 1 from slug_anterior where slug = buscado and organizacion_id is distinct from propia) $$;

/* Clínicas que la tarea diaria debe revisar una por una, cada una con su contexto. */
create function suscripciones_por_revisar(ahora timestamptz) returns setof uuid language sql stable security definer
  set search_path = public, pg_temp as $$
  select organizacion_id from suscripcion where fin < ahora + interval '8 days'
  union
  select organizacion_id from pago_suscripcion where estado = 'PENDIENTE' and alertado_en is null $$;

/* Lista para el superadministrador. Vacía para cualquier otro usuario. */
create function plataforma_organizaciones() returns table (
    id uuid, nombre text, slug text, ciudad text, especialidad text, tipo text, estado text, creado_en timestamptz,
    plan text, estado_suscripcion text, fin timestamptz, pago_en_revision boolean)
  language sql stable security definer set search_path = public, pg_temp as $$
  select o.id, o.nombre, o.slug::text, o.ciudad, o.especialidad, o.tipo, o.estado, o.creado_en,
         s.plan, s.estado, s.fin,
         exists (select 1 from pago_suscripcion p where p.organizacion_id = o.id and p.estado = 'PENDIENTE')
  from organizacion o join suscripcion s on s.organizacion_id = o.id
  where exists (select 1 from usuario u where u.id = ctx_usuario() and u.superadmin and u.estado = 'ACTIVO') $$;

revoke all on function invitacion_organizacion(bytea), slug_libre(citext, uuid), suscripciones_por_revisar(timestamptz),
  plataforma_organizaciones() from public;
grant execute on function invitacion_organizacion(bytea), slug_libre(citext, uuid), suscripciones_por_revisar(timestamptz),
  plataforma_organizaciones() to citas_app;
grant execute on function ctx_usuario(), ctx_organizacion() to citas_sistema;
grant create on schema public to citas_sistema;
alter function invitacion_organizacion(bytea) owner to citas_sistema;
alter function slug_libre(citext, uuid) owner to citas_sistema;
alter function suscripciones_por_revisar(timestamptz) owner to citas_sistema;
alter function plataforma_organizaciones() owner to citas_sistema;
-- Ya es de citas_sistema: solo ese rol puede reemplazarla.
set local role citas_sistema;
create or replace function limpiar_vencidos() returns void language sql security definer set search_path = public, pg_temp as $$
  delete from idempotencia where creado_en < now() - interval '24 hours';
  delete from recuperacion_password where expira_en < now() - interval '7 days';
  delete from verificacion_email where expira_en < now() - interval '7 days';
  delete from slug_anterior where expira_en < now();
  delete from sesion where expira_en < now() - interval '7 days' or revocado_en < now() - interval '30 days';
$$;
reset role;
revoke create on schema public from citas_sistema;

-- ------------------------------------------------------------------ permisos
grant select on especialidad, plan, plan_funcion to citas_app;
grant insert, update on organizacion to citas_app;
grant select, insert, update, delete on slug_anterior to citas_app;
grant select, insert, update on configuracion_organizacion, suscripcion, pago_suscripcion, invitacion, verificacion_email to citas_app;
grant select, insert, delete on archivo to citas_app;
grant select, insert, update on uso_mensual to citas_app;
grant insert, update on membresia to citas_app;
-- Por columnas: un error en el sistema no puede crear un superadministrador.
revoke update on usuario from citas_app;
grant insert (id, email, telefono, nombre, apellido, password_hash, email_verificado_en, ultimo_acceso_en,
  intentos_fallidos, intentos_desde, bloqueado_hasta, estado) on usuario to citas_app;
grant update (telefono, nombre, apellido, password_hash, email_verificado_en, ultimo_acceso_en,
  intentos_fallidos, intentos_desde, bloqueado_hasta, estado) on usuario to citas_app;
