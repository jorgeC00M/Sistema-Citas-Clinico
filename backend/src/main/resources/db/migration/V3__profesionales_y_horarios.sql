-- M2: sedes, profesionales, servicios, horarios y feriados.

-- ------------------------------------------------------------------ catálogos
create table plantilla_servicio (
  id                        integer primary key,
  especialidad              text not null references especialidad (codigo),
  nombre                    text not null,
  categoria                 text not null,
  duracion_min              integer not null,
  buffer_despues_min        integer not null default 0,
  modalidad                 text not null default 'PRESENCIAL',
  solo_pacientes_existentes boolean not null default false
);
comment on table plantilla_servicio is 'Servicios sugeridos por especialidad. La clínica los copia y los cambia (PRO-07).';
insert into plantilla_servicio (id, especialidad, nombre, categoria, duracion_min, buffer_despues_min, modalidad, solo_pacientes_existentes) values
  (101, 'ODONTOLOGIA_GENERAL', 'Consulta y diagnóstico', 'Consultas', 30, 0, 'PRESENCIAL', false),
  (102, 'ODONTOLOGIA_GENERAL', 'Limpieza dental', 'Prevención', 45, 10, 'PRESENCIAL', false),
  (103, 'ODONTOLOGIA_GENERAL', 'Curación', 'Tratamientos', 40, 10, 'PRESENCIAL', false),
  (104, 'ODONTOLOGIA_GENERAL', 'Extracción simple', 'Tratamientos', 30, 10, 'PRESENCIAL', false),
  (105, 'ODONTOLOGIA_GENERAL', 'Endodoncia', 'Tratamientos', 90, 10, 'PRESENCIAL', false),
  (111, 'ORTODONCIA', 'Consulta de ortodoncia', 'Consultas', 40, 0, 'PRESENCIAL', false),
  (112, 'ORTODONCIA', 'Colocación de brackets', 'Tratamientos', 90, 10, 'PRESENCIAL', false),
  (113, 'ORTODONCIA', 'Control de ortodoncia', 'Controles', 20, 0, 'PRESENCIAL', true),
  (121, 'ENDODONCIA', 'Evaluación', 'Consultas', 30, 0, 'PRESENCIAL', false),
  (122, 'ENDODONCIA', 'Endodoncia', 'Tratamientos', 90, 10, 'PRESENCIAL', false),
  (131, 'ODONTOPEDIATRIA', 'Consulta infantil', 'Consultas', 30, 0, 'PRESENCIAL', false),
  (132, 'ODONTOPEDIATRIA', 'Aplicación de flúor', 'Prevención', 20, 5, 'PRESENCIAL', false),
  (133, 'ODONTOPEDIATRIA', 'Sellantes', 'Prevención', 40, 10, 'PRESENCIAL', false),
  (201, 'MEDICINA_GENERAL', 'Consulta general', 'Consultas', 20, 0, 'PRESENCIAL', false),
  (202, 'MEDICINA_GENERAL', 'Control o revisión de resultados', 'Controles', 15, 0, 'PRESENCIAL', true),
  (211, 'PEDIATRIA', 'Consulta pediátrica', 'Consultas', 30, 0, 'PRESENCIAL', false),
  (212, 'PEDIATRIA', 'Control de niño sano', 'Controles', 30, 0, 'PRESENCIAL', false),
  (221, 'GINECOLOGIA', 'Consulta ginecológica', 'Consultas', 30, 0, 'PRESENCIAL', false),
  (222, 'GINECOLOGIA', 'Control prenatal', 'Controles', 30, 0, 'PRESENCIAL', false),
  (223, 'GINECOLOGIA', 'Ecografía', 'Estudios', 30, 5, 'PRESENCIAL', false),
  (231, 'CARDIOLOGIA', 'Consulta cardiológica', 'Consultas', 30, 0, 'PRESENCIAL', false),
  (232, 'CARDIOLOGIA', 'Electrocardiograma', 'Estudios', 20, 5, 'PRESENCIAL', false),
  (241, 'DERMATOLOGIA', 'Consulta dermatológica', 'Consultas', 30, 0, 'PRESENCIAL', false),
  (242, 'DERMATOLOGIA', 'Control', 'Controles', 20, 0, 'PRESENCIAL', true),
  (251, 'OFTALMOLOGIA', 'Consulta oftalmológica', 'Consultas', 30, 0, 'PRESENCIAL', false),
  (252, 'OFTALMOLOGIA', 'Medición de la vista', 'Estudios', 20, 0, 'PRESENCIAL', false),
  (261, 'TRAUMATOLOGIA', 'Consulta de traumatología', 'Consultas', 30, 0, 'PRESENCIAL', false),
  (262, 'TRAUMATOLOGIA', 'Control', 'Controles', 20, 0, 'PRESENCIAL', true),
  (271, 'MEDICINA_INTERNA', 'Consulta de medicina interna', 'Consultas', 30, 0, 'PRESENCIAL', false),
  (272, 'MEDICINA_INTERNA', 'Control', 'Controles', 20, 0, 'PRESENCIAL', true),
  (301, 'PSICOLOGIA', 'Sesión individual', 'Sesiones', 50, 10, 'AMBAS', false),
  (302, 'PSICOLOGIA', 'Sesión de pareja', 'Sesiones', 80, 10, 'AMBAS', false),
  (311, 'NUTRICION', 'Primera consulta', 'Consultas', 45, 0, 'AMBAS', false),
  (312, 'NUTRICION', 'Control', 'Controles', 30, 0, 'AMBAS', true),
  (321, 'FISIOTERAPIA', 'Evaluación', 'Consultas', 45, 0, 'PRESENCIAL', false),
  (322, 'FISIOTERAPIA', 'Sesión', 'Sesiones', 45, 5, 'PRESENCIAL', false),
  (991, 'OTRA', 'Consulta', 'Consultas', 30, 0, 'PRESENCIAL', false);

/* Se cargan por año: cada enero, un decreto puede mover alguno (infra/runbooks/feriados.md). */
create table feriado (
  id           integer primary key generated always as identity,
  fecha        date not null,
  nombre       text not null,
  departamento text check (departamento in ('CHUQUISACA', 'LA_PAZ', 'COCHABAMBA', 'ORURO', 'POTOSI', 'TARIJA', 'SANTA_CRUZ', 'BENI', 'PANDO')),
  unique nulls not distinct (fecha, departamento)
);
comment on column feriado.departamento is 'Nulo = nacional.';
insert into feriado (fecha, nombre, departamento) values
  ('2027-01-01', 'Año Nuevo', null),
  ('2027-01-22', 'Día del Estado Plurinacional', null),
  ('2027-02-08', 'Lunes de Carnaval', null),
  ('2027-02-09', 'Martes de Carnaval', null),
  ('2027-02-10', 'Aniversario de Oruro', 'ORURO'),
  ('2027-03-26', 'Viernes Santo', null),
  ('2027-04-15', 'Aniversario de Tarija', 'TARIJA'),
  ('2027-05-01', 'Día del Trabajo', null),
  ('2027-05-25', 'Aniversario de Chuquisaca', 'CHUQUISACA'),
  ('2027-05-27', 'Corpus Christi', null),
  ('2027-06-21', 'Año Nuevo Andino Amazónico', null),
  ('2027-07-16', 'Aniversario de La Paz', 'LA_PAZ'),
  ('2027-08-06', 'Día de la Independencia', null),
  ('2027-09-14', 'Aniversario de Cochabamba', 'COCHABAMBA'),
  ('2027-09-24', 'Aniversario de Santa Cruz', 'SANTA_CRUZ'),
  ('2027-09-24', 'Aniversario de Pando', 'PANDO'),
  ('2027-11-02', 'Todos Santos', null),
  ('2027-11-10', 'Aniversario de Potosí', 'POTOSI'),
  ('2027-11-18', 'Aniversario de Beni', 'BENI'),
  ('2027-12-25', 'Navidad', null),
  -- 2028: los que caen domingo ya están en su lunes.
  ('2028-01-01', 'Año Nuevo', null),
  ('2028-01-22', 'Día del Estado Plurinacional', null),
  ('2028-02-10', 'Aniversario de Oruro', 'ORURO'),
  ('2028-02-28', 'Lunes de Carnaval', null),
  ('2028-02-29', 'Martes de Carnaval', null),
  ('2028-04-14', 'Viernes Santo', null),
  ('2028-04-15', 'Aniversario de Tarija', 'TARIJA'),
  ('2028-05-01', 'Día del Trabajo', null),
  ('2028-05-25', 'Aniversario de Chuquisaca', 'CHUQUISACA'),
  ('2028-06-15', 'Corpus Christi', null),
  ('2028-06-21', 'Año Nuevo Andino Amazónico', null),
  ('2028-07-17', 'Aniversario de La Paz', 'LA_PAZ'),
  ('2028-08-07', 'Día de la Independencia', null),
  ('2028-09-14', 'Aniversario de Cochabamba', 'COCHABAMBA'),
  ('2028-09-25', 'Aniversario de Santa Cruz', 'SANTA_CRUZ'),
  ('2028-09-25', 'Aniversario de Pando', 'PANDO'),
  ('2028-11-02', 'Todos Santos', null),
  ('2028-11-10', 'Aniversario de Potosí', 'POTOSI'),
  ('2028-11-18', 'Aniversario de Beni', 'BENI'),
  ('2028-12-25', 'Navidad', null);

-- Feriados en que esta clínica sí atiende (PRO-17).
create table feriado_trabajado (
  organizacion_id uuid not null references organizacion (id),
  feriado_id      integer not null references feriado (id),
  primary key (organizacion_id, feriado_id)
);

-- --------------------------------------------------------------------- sedes
create table sede (
  id                    uuid primary key,
  organizacion_id       uuid not null references organizacion (id),
  nombre                text not null,
  direccion             text,
  referencia            text,
  ciudad                text not null,
  departamento          text check (departamento in ('CHUQUISACA', 'LA_PAZ', 'COCHABAMBA', 'ORURO', 'POTOSI', 'TARIJA', 'SANTA_CRUZ', 'BENI', 'PANDO')),
  latitud               numeric(9, 6) check (latitud between -90 and 90),
  longitud              numeric(9, 6) check (longitud between -180 and 180),
  telefono              text,
  whatsapp              text,
  zona_horaria          text not null default 'America/La_Paz',
  instrucciones_llegada text,
  activa                boolean not null default true,
  version               integer not null default 1,
  creado_en             timestamptz not null default now(),
  unique (organizacion_id, id),
  check ((latitud is null) = (longitud is null))
);
comment on column sede.departamento is 'Decide qué feriados departamentales aplican. Nulo = solo los nacionales.';

-- ------------------------------------------------------------- profesionales
alter table archivo drop constraint archivo_uso_check;
alter table archivo add constraint archivo_uso_check check (uso in ('LOGO', 'COMPROBANTE', 'FOTO'));

create table profesional (
  id                      uuid primary key,
  organizacion_id         uuid not null references organizacion (id),
  usuario_id              uuid references usuario (id),
  nombre_publico          text not null,
  titulo                  text,
  especialidades          text[] not null default '{}',
  matricula               text,
  colegio                 text,
  biografia               text check (length(biografia) <= 600),
  idiomas                 text[] not null default '{}',
  foto_id                 uuid references archivo (id),
  slug                    text not null,
  color                   text not null default '#0f766e' check (color ~ '^#[0-9a-f]{6}$'),
  visible_online          boolean not null default true,
  acepta_nuevos_pacientes boolean not null default true,
  activo                  boolean not null default true,
  preferente              boolean not null default false,
  version                 integer not null default 1,
  horario_version         integer not null default 1,
  creado_en               timestamptz not null default now(),
  unique (organizacion_id, id),
  unique (organizacion_id, slug),
  unique (organizacion_id, usuario_id)
);
comment on column profesional.usuario_id is 'Nulo = no entra al sistema; recepción maneja su agenda (PRO-01).';
comment on column profesional.preferente is 'Elegido para seguir recibiendo citas si el plan admite menos profesionales (PLT-08).';

create table servicio (
  id                        uuid primary key,
  organizacion_id           uuid not null references organizacion (id),
  nombre                    text not null,
  descripcion               text,
  categoria                 text,
  especialidad              text references especialidad (codigo),
  duracion_min              integer not null check (duracion_min between 5 and 480),
  buffer_antes_min          integer not null default 0 check (buffer_antes_min between 0 and 120),
  buffer_despues_min        integer not null default 0 check (buffer_despues_min between 0 and 120),
  precio_centavos           integer check (precio_centavos >= 0),
  mostrar_precio            boolean not null default true,
  modalidad                 text not null default 'PRESENCIAL' check (modalidad in ('PRESENCIAL', 'VIRTUAL', 'AMBAS')),
  visible_online            boolean not null default true,
  requiere_aprobacion       boolean,
  solo_pacientes_existentes boolean not null default false,
  instrucciones_previas     text,
  nombre_sensible           boolean not null default false,
  activo                    boolean not null default true,
  version                   integer not null default 1,
  creado_en                 timestamptz not null default now(),
  unique (organizacion_id, id)
);
comment on column servicio.precio_centavos is 'Nulo = a consultar.';
comment on column servicio.requiere_aprobacion is 'Nulo = lo que diga la configuración de la clínica.';
create unique index servicio_nombre on servicio (organizacion_id, lower(nombre)) where activo;

create table servicio_profesional (
  organizacion_id uuid not null,
  servicio_id     uuid not null,
  profesional_id  uuid not null,
  duracion_min    integer check (duracion_min between 5 and 480),
  precio_centavos integer check (precio_centavos >= 0),
  primary key (servicio_id, profesional_id),
  -- Con la clínica en la clave: no se pueden unir registros de dos clínicas.
  foreign key (organizacion_id, servicio_id) references servicio (organizacion_id, id),
  foreign key (organizacion_id, profesional_id) references profesional (organizacion_id, id)
);
comment on column servicio_profesional.duracion_min is 'Nulo = la del servicio. Igual el precio (PRO-09).';
create index servicio_profesional_profesional on servicio_profesional (organizacion_id, profesional_id);

-- ------------------------------------------------------------------ horarios
-- Cada horario vale desde su fecha hasta que empieza el siguiente: así no hay huecos ni cruces entre versiones (PRO-18).
create table horario (
  id              uuid primary key,
  organizacion_id uuid not null,
  profesional_id  uuid not null,
  desde           date not null,
  unique (profesional_id, desde),
  unique (organizacion_id, id),
  foreign key (organizacion_id, profesional_id) references profesional (organizacion_id, id)
);
create table horario_bloque (
  id              uuid primary key,
  organizacion_id uuid not null,
  horario_id      uuid not null,
  sede_id         uuid not null,
  dia             integer not null check (dia between 1 and 7),
  inicio          time not null,
  fin             time not null,
  modalidad       text not null default 'AMBAS' check (modalidad in ('PRESENCIAL', 'VIRTUAL', 'AMBAS')),
  servicios       uuid[] not null default '{}',
  check (inicio < fin),
  foreign key (organizacion_id, horario_id) references horario (organizacion_id, id) on delete cascade,
  foreign key (organizacion_id, sede_id) references sede (organizacion_id, id)
);
comment on column horario_bloque.dia is '1 = lunes … 7 = domingo.';
comment on column horario_bloque.servicios is 'Vacío = todos los que presta (PRO-14).';
create index horario_bloque_horario on horario_bloque (horario_id);
create index horario_bloque_sede on horario_bloque (sede_id);

create table excepcion_horario (
  id              uuid primary key,
  organizacion_id uuid not null references organizacion (id),
  profesional_id  uuid,
  sede_id         uuid,
  tipo            text not null check (tipo in ('BLOQUEO', 'HORARIO_EXTRA')),
  inicio          timestamptz not null,
  fin             timestamptz not null,
  motivo          text,
  creado_por      uuid references usuario (id),
  creado_en       timestamptz not null default now(),
  check (inicio < fin),
  check (tipo = 'BLOQUEO' or (profesional_id is not null and sede_id is not null)),
  foreign key (organizacion_id, profesional_id) references profesional (organizacion_id, id),
  foreign key (organizacion_id, sede_id) references sede (organizacion_id, id)
);
comment on column excepcion_horario.profesional_id is 'Nulo = cierra toda la sede, o toda la clínica si tampoco hay sede.';
create index excepcion_horario_fechas on excepcion_horario (organizacion_id, fin);

alter table configuracion_organizacion
  add column traslado_minimo_min integer not null default 30 check (traslado_minimo_min between 0 and 240);
comment on column configuracion_organizacion.traslado_minimo_min is 'Descanso entre bloques de sedes distintas (PRO-15).';

alter table invitacion add column profesional_id uuid;
alter table invitacion add foreign key (organizacion_id, profesional_id) references profesional (organizacion_id, id);
create unique index invitacion_un_perfil on invitacion (profesional_id)
  where profesional_id is not null and aceptada_en is null and anulada_en is null;

-- ----------------------------------------------------------------------- RLS
do $$
declare tabla text;
begin
  foreach tabla in array array['sede', 'profesional', 'servicio', 'servicio_profesional', 'horario', 'horario_bloque',
                               'excepcion_horario', 'feriado_trabajado'] loop
    execute format('alter table %I enable row level security', tabla);
    execute format('alter table %I force row level security', tabla);
    execute format('create policy por_organizacion on %I using (organizacion_id = ctx_organizacion()) '
                || 'with check (organizacion_id = ctx_organizacion())', tabla);
  end loop;
end $$;

-- ------------------------------------------------- clínicas que ya existían
-- Cada una recibe su sede y un perfil por cada persona que atiende.
do $$
declare clinica record;
begin
  for clinica in select id, coalesce(ciudad, 'Sin definir') as ciudad, zona_horaria from organizacion loop
    perform set_config('app.organizacion_id', clinica.id::text, true);
    insert into sede (id, organizacion_id, nombre, ciudad, zona_horaria)
      values (uuidv7(), clinica.id, 'Sede principal', clinica.ciudad, clinica.zona_horaria);
    insert into profesional (id, organizacion_id, usuario_id, nombre_publico, slug)
      select uuidv7(), clinica.id, u.id, u.nombre || ' ' || u.apellido, 'p-' || left(u.id::text, 8) || right(u.id::text, 4)
      from membresia m join usuario u on u.id = m.usuario_id
      where m.organizacion_id = clinica.id and 'PROFESIONAL' = any (m.roles) and m.estado = 'ACTIVO';
  end loop;
  perform set_config('app.organizacion_id', '', true);
end $$;

-- ------------------------------------------------------------------ permisos
grant select on plantilla_servicio, feriado to citas_app;
grant select, insert, update on sede, profesional, servicio to citas_app;
grant select, insert, delete on servicio_profesional, horario_bloque, excepcion_horario, feriado_trabajado to citas_app;
grant select, insert, delete on horario to citas_app;
