-- M0: organizaciones, usuarios, sesiones, auditoría e idempotencia.
-- Toda tabla de negocio lleva organizacion_id, RLS y FORCE (01_TRANSVERSAL §1, ROB-03).

create extension if not exists citext;
create extension if not exists pgcrypto;
create extension if not exists btree_gist;
create extension if not exists unaccent;
create extension if not exists pg_trgm;

-- Contexto de la transacción. Vacío equivale a "sin permiso": las políticas no devuelven filas.
create function ctx_organizacion() returns uuid language sql stable parallel safe
  as $$ select nullif(current_setting('app.organizacion_id', true), '')::uuid $$;
create function ctx_usuario() returns uuid language sql stable parallel safe
  as $$ select nullif(current_setting('app.usuario_id', true), '')::uuid $$;

-- ---------------------------------------------------------------- plataforma
create table organizacion (
  id                uuid primary key default uuidv7(),
  nombre            text not null,
  slug              citext not null unique,
  tipo              text not null check (tipo in ('CONSULTORIO', 'CLINICA')),
  perfil            text not null check (perfil in ('MEDICO', 'ODONTOLOGICO', 'MIXTO', 'OTRO')),
  zona_horaria      text not null default 'America/La_Paz',
  moneda            char(3) not null default 'BOB',
  pais              char(2) not null default 'BO',
  estado            text not null default 'ACTIVA' check (estado in ('ACTIVA', 'SUSPENDIDA', 'CANCELADA')),
  motivo_suspension text,
  cancelada_en      timestamptz,
  creado_en         timestamptz not null default now()
);
comment on table organizacion is 'Sin RLS: hace falta para iniciar sesión y para resolver la dirección pública.';

-- ----------------------------------------------------------------- identidad
create table usuario (
  id                uuid primary key default uuidv7(),
  email             citext not null unique,
  telefono          text,
  nombre            text not null,
  apellido          text not null,
  password_hash     text,
  email_verificado_en timestamptz,
  ultimo_acceso_en  timestamptz,
  intentos_fallidos integer not null default 0,
  intentos_desde    timestamptz,
  bloqueado_hasta   timestamptz,
  estado            text not null default 'ACTIVO' check (estado in ('ACTIVO', 'INACTIVO')),
  creado_en         timestamptz not null default now()
);
comment on table usuario is 'Sin RLS: hace falta para iniciar sesión.';

create table membresia (
  id               uuid primary key default uuidv7(),
  usuario_id       uuid not null references usuario (id),
  organizacion_id  uuid not null references organizacion (id),
  roles            text[] not null check (cardinality(roles) > 0 and roles <@ array['ADMIN', 'PROFESIONAL', 'RECEPCION']),
  estado           text not null check (estado in ('INVITADO', 'ACTIVO', 'SUSPENDIDO')),
  permisos_version integer not null default 1,
  creado_en        timestamptz not null default now(),
  unique (usuario_id, organizacion_id)
);
create index membresia_organizacion on membresia (organizacion_id);
alter table membresia enable row level security;
alter table membresia force row level security;
create policy por_organizacion on membresia
  using (organizacion_id = ctx_organizacion()) with check (organizacion_id = ctx_organizacion());
-- Solo mientras no hay clínica activa: permite elegirla al entrar sin mezclar datos después.
create policy propias_al_entrar on membresia for select
  using (ctx_organizacion() is null and usuario_id = ctx_usuario());

create table sesion (
  id                     uuid primary key default uuidv7(),
  usuario_id             uuid not null references usuario (id),
  organizacion_activa_id uuid references organizacion (id),
  ip                     inet,
  user_agent             text,
  creado_en              timestamptz not null,
  ultimo_uso_en          timestamptz not null,
  expira_en              timestamptz not null,
  revocado_en            timestamptz,
  motivo_revocacion      text
);
create index sesion_usuario on sesion (usuario_id) where revocado_en is null;

create table sesion_token (
  token_hash bytea primary key,
  sesion_id  uuid not null references sesion (id) on delete cascade,
  creado_en  timestamptz not null,
  rotado_en  timestamptz
);
create index sesion_token_sesion on sesion_token (sesion_id);

create table recuperacion_password (
  token_hash bytea primary key,
  usuario_id uuid not null references usuario (id),
  creado_en  timestamptz not null,
  expira_en  timestamptz not null,
  usado_en   timestamptz
);
create index recuperacion_password_usuario on recuperacion_password (usuario_id);

-- ----------------------------------------------------------------- auditoría
create table auditoria (
  id              uuid primary key default uuidv7(),
  organizacion_id uuid references organizacion (id),
  usuario_id      uuid,
  accion          text not null,
  entidad         text not null,
  entidad_id      uuid,
  cambios         jsonb,
  ip              inet,
  user_agent      text,
  creado_en       timestamptz not null default now()
);
create index auditoria_organizacion on auditoria (organizacion_id, creado_en desc);
comment on column auditoria.organizacion_id is 'Nulo solo en hechos previos a elegir clínica, como un inicio de sesión fallido.';
alter table auditoria enable row level security;
alter table auditoria force row level security;
create policy leer on auditoria for select using (organizacion_id = ctx_organizacion());
create policy escribir on auditoria for insert with check (organizacion_id is not distinct from ctx_organizacion());

-- -------------------------------------------------------------- idempotencia
create table idempotencia (
  organizacion_id   uuid not null references organizacion (id),
  ambito            text not null,
  clave             text not null check (length(clave) between 8 and 100),
  peticion_hash     bytea not null,
  respuesta_cifrada text,
  creado_en         timestamptz not null default now(),
  primary key (organizacion_id, ambito, clave)
);
create index idempotencia_creado on idempotencia (creado_en);
alter table idempotencia enable row level security;
alter table idempotencia force row level security;
create policy por_organizacion on idempotencia
  using (organizacion_id = ctx_organizacion()) with check (organizacion_id = ctx_organizacion());

-- -------------------------------------------------------- tareas programadas
-- Tabla de db-scheduler. No guarda datos personales.
create table scheduled_tasks (
  task_name            text not null,
  task_instance        text not null,
  task_data            bytea,
  execution_time       timestamptz not null,
  picked               boolean not null,
  picked_by            text,
  last_success         timestamptz,
  last_failure         timestamptz,
  consecutive_failures integer,
  last_heartbeat       timestamptz,
  version              bigint not null,
  priority             smallint,
  primary key (task_name, task_instance)
);
create index scheduled_tasks_ejecucion on scheduled_tasks (execution_time);
create index scheduled_tasks_latido on scheduled_tasks (last_heartbeat);

-- Limpieza que recorre todas las clínicas. Corre como citas_sistema, que solo puede borrar lo vencido.
create function limpiar_vencidos() returns void language sql security definer set search_path = public, pg_temp as $$
  delete from idempotencia where creado_en < now() - interval '24 hours';
  delete from recuperacion_password where expira_en < now() - interval '7 days';
  delete from sesion where expira_en < now() - interval '7 days' or revocado_en < now() - interval '30 days';
$$;
revoke all on function limpiar_vencidos() from public;
grant execute on function limpiar_vencidos() to citas_app;
grant select, delete on idempotencia, recuperacion_password, sesion to citas_sistema;
grant create on schema public to citas_sistema;
alter function limpiar_vencidos() owner to citas_sistema;
revoke create on schema public from citas_sistema;

-- ------------------------------------------------------------------ permisos
-- Solo lo que el sistema usa. auditoria no admite update ni delete (TRV-15).
grant execute on function ctx_organizacion(), ctx_usuario() to citas_app;
grant select on organizacion to citas_app;
grant select, update on usuario to citas_app;
grant select on membresia to citas_app;
grant select, insert, update on sesion, sesion_token, recuperacion_password to citas_app;
grant select, insert on auditoria to citas_app;
grant select, insert, update on idempotencia to citas_app;
grant select, insert, update, delete on scheduled_tasks to citas_app;
