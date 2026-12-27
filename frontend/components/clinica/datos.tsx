"use client";

import { useQueryClient } from "@tanstack/react-query";
import { useForm } from "react-hook-form";
import { Aviso, AvisoError } from "@/components/ui/aviso";
import { Boton } from "@/components/ui/boton";
import { Campo, Grupo, Opcion, Seleccion } from "@/components/ui/campo";
import { Tarjeta } from "@/components/ui/tarjeta";
import {
  type DatosClinica as Datos,
  type EdicionClinica,
  EdicionClinicaModulosItem,
  EdicionClinicaPerfil,
  EdicionClinicaTipo,
  getDatosQueryKey,
  getSituacionQueryKey,
  getYoQueryKey,
  useCambiarDatos,
  useDatos,
  useEspecialidades,
} from "@/lib/api/generado";
import { campos, erroresDe } from "@/lib/formulario";
import { t } from "@/textos/es";

export function DatosClinica({ alGuardar }: { alGuardar?: () => void }) {
  const { data, error } = useDatos();
  if (error) return <AvisoError>{error.message}</AvisoError>;
  // La versión en la clave: al guardar o recargar, el formulario parte de lo último que hay en el servidor.
  return data ? <Formulario key={data.version} datos={data} alGuardar={alGuardar} /> : <p className="text-tenue">{t.cargando}</p>;
}

function Formulario({ datos, alGuardar }: { datos: Datos; alGuardar?: () => void }) {
  const consultas = useQueryClient();
  const especialidades = useEspecialidades();
  const form = useForm<EdicionClinica>({
    defaultValues: {
      nombre: datos.nombre,
      tipo: datos.tipo,
      perfil: datos.perfil,
      especialidad: datos.especialidad ?? "",
      ciudad: datos.ciudad ?? "",
      telefono: datos.telefono ?? "",
      email: datos.email ?? "",
      nit: datos.nit ?? "",
      razonSocial: datos.razonSocial ?? "",
      modulos: datos.modulos,
      version: datos.version,
    },
  });
  const guardar = useCambiarDatos({
    mutation: {
      onSuccess: async (nuevos) => {
        consultas.setQueryData(getDatosQueryKey(), nuevos);
        void consultas.invalidateQueries({ queryKey: getYoQueryKey() });
        await consultas.invalidateQueries({ queryKey: getSituacionQueryKey() });
        alGuardar?.();
      },
    },
  });
  const campo = campos(form, guardar.error);
  const m = t.miClinica;

  return (
    <Tarjeta titulo={m.datos}>
      <form noValidate className="space-y-4" onSubmit={form.handleSubmit((d) => guardar.mutate({ data: d }))}>
        <div className="grid gap-4 sm:grid-cols-2">
          <Campo etiqueta={m.nombre} {...campo("nombre")} />
          <Seleccion etiqueta={t.registro.especialidad} {...campo("especialidad")}>
            <option value="">{t.elige}</option>
            {/* Mientras carga la lista, conserva la elegida. */}
            {(especialidades.data ?? (datos.especialidad ? [{ codigo: datos.especialidad, nombre: t.cargando }] : [])).map((e) => (
              <option key={e.codigo} value={e.codigo}>
                {e.nombre}
              </option>
            ))}
          </Seleccion>
          <Seleccion etiqueta={m.tipo} {...campo("tipo")}>
            {Object.values(EdicionClinicaTipo).map((v) => (
              <option key={v} value={v}>
                {m[v]}
              </option>
            ))}
          </Seleccion>
          <Seleccion etiqueta={m.perfil} {...campo("perfil")}>
            {Object.values(EdicionClinicaPerfil).map((v) => (
              <option key={v} value={v}>
                {m.perfiles[v]}
              </option>
            ))}
          </Seleccion>
          <Campo etiqueta={t.registro.ciudad} {...campo("ciudad")} />
          <Campo etiqueta={m.telefono} type="tel" {...campo("telefono")} />
          <Campo etiqueta={m.email} type="email" ayuda={m.ayudaEmail} {...campo("email")} />
          <Campo etiqueta={m.nit} inputMode="numeric" {...campo("nit")} />
          <Campo etiqueta={m.razonSocial} {...campo("razonSocial")} />
        </div>
        <Grupo titulo={m.modulos}>
          {Object.values(EdicionClinicaModulosItem).map((v) => (
            <Opcion key={v} value={v} etiqueta={m[v]} {...form.register("modulos")} />
          ))}
        </Grupo>
        {guardar.error && Object.keys(erroresDe(guardar.error)).length === 0 && <AvisoError>{guardar.error.message}</AvisoError>}
        <Boton type="submit" disabled={guardar.isPending}>
          {guardar.isPending ? t.guardando : t.guardar}
        </Boton>
      </form>
    </Tarjeta>
  );
}

/** Confirma que se guardó, aunque el formulario se haya vuelto a crear. */
export function Guardado({ visible }: { visible: boolean }) {
  return visible ? <Aviso tono="exito">{t.guardado}</Aviso> : null;
}
