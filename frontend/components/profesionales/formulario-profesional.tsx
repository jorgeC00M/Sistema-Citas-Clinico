"use client";

import { useState } from "react";
import { useForm } from "react-hook-form";
import { Area, Campo, Grupo, Opcion } from "@/components/ui/campo";
import { Pie } from "@/components/ui/pie";
import { SubirImagen } from "@/components/ui/subir-imagen";
import { useAlGuardar } from "@/lib/al-guardar";
import {
  getFotoUrl,
  type ProfesionalVista,
  useCambiarFoto,
  useCambiarProfesional,
  useCrearProfesional,
  useEspecialidades,
  useQuitarFoto,
} from "@/lib/api/generado";
import { campos, erroresDe } from "@/lib/formulario";
import { t } from "@/textos/es";

const p = t.profesionales;

type Props = {
  profesional?: ProfesionalVista;
  /** Para no elegirla otra vez al crear al primero. */
  especialidad?: string | null;
  alGuardar?: () => void;
  cerrar?: () => void;
};

/** Crea un profesional o cambia el perfil del indicado. */
export function FormularioProfesional({ profesional, especialidad, alGuardar, cerrar }: Props) {
  const especialidades = useEspecialidades();
  const elegidas = profesional?.especialidades.length ? profesional.especialidades : especialidad ? [especialidad] : [];
  const form = useForm({
    defaultValues: {
      titulo: profesional?.titulo ?? "",
      nombrePublico: profesional?.nombrePublico ?? "",
      matricula: profesional?.matricula ?? "",
      colegio: profesional?.colegio ?? "",
      biografia: profesional?.biografia ?? "",
      idiomas: profesional?.idiomas.join(", ") ?? "",
      color: profesional?.color ?? null,
      visibleOnline: profesional?.visibleOnline ?? true,
      aceptaNuevosPacientes: profesional?.aceptaNuevosPacientes ?? true,
      version: profesional?.version ?? 1,
    },
  });
  // Aparte del formulario: su lista llega después que la pantalla.
  const [marcadas, setMarcadas] = useState(elegidas);
  const opciones = useAlGuardar(alGuardar);
  const crear = useCrearProfesional(opciones);
  const cambiar = useCambiarProfesional(opciones);
  const accion = profesional ? cambiar : crear;
  const campo = campos(form, accion.error);
  const errores = erroresDe(accion.error);
  const enviar = form.handleSubmit(({ idiomas, ...d }) => {
    const data = { ...d, especialidades: marcadas, idiomas: idiomas.split(",").map((i) => i.trim()).filter(Boolean) };
    if (profesional) cambiar.mutate({ id: profesional.id, data });
    else crear.mutate({ data });
  });

  return (
    <form noValidate className="space-y-4" onSubmit={enviar}>
      <div className="grid gap-4 sm:grid-cols-[8rem_1fr]">
        <Campo etiqueta={p.titulo} placeholder="Dra." {...campo("titulo")} />
        <Campo etiqueta={p.nombre} {...campo("nombrePublico")} />
      </div>
      <Grupo titulo={p.especialidades} error={errores.especialidades}>
        <div className="grid gap-2 sm:grid-cols-2">
          {especialidades.data?.map((e) => (
            <Opcion
              key={e.codigo}
              etiqueta={e.nombre}
              checked={marcadas.includes(e.codigo)}
              onChange={(ev) => setMarcadas(ev.target.checked ? [...marcadas, e.codigo] : marcadas.filter((c) => c !== e.codigo))}
            />
          ))}
        </div>
      </Grupo>
      <div className="grid gap-4 sm:grid-cols-2">
        <Campo etiqueta={p.matricula} {...campo("matricula")} />
        <Campo etiqueta={p.colegio} {...campo("colegio")} />
      </div>
      <Area etiqueta={p.biografia} ayuda={p.ayudaBiografia} maxLength={600} {...campo("biografia")} />
      <Campo etiqueta={p.idiomas} ayuda={p.ayudaIdiomas} {...campo("idiomas")} error={Object.entries(errores).find(([k]) => k.startsWith("idiomas"))?.[1]} />
      <Opcion etiqueta={p.visible} ayuda={p.ayudaVisible} {...form.register("visibleOnline")} />
      <Opcion etiqueta={p.nuevos} ayuda={p.ayudaNuevos} {...form.register("aceptaNuevosPacientes")} />
      <Pie error={accion.error} ocupado={accion.isPending} cerrar={cerrar} />
    </form>
  );
}

export function FotoProfesional({ profesional }: { profesional: ProfesionalVista }) {
  const alGuardar = useAlGuardar();
  const cambiar = useCambiarFoto(alGuardar);
  const quitar = useQuitarFoto(alGuardar);
  const { id } = profesional;
  return (
    <SubirImagen
      url={getFotoUrl(id)}
      hay={profesional.tieneFoto}
      descripcion={`${p.fotoDe} ${profesional.nombrePublico}`}
      textos={{ subir: p.subirFoto, cambiar: p.cambiarFoto }}
      cambiar={{ ...cambiar, mutate: (archivo) => cambiar.mutate({ id, data: { archivo } }) }}
      quitar={{ ...quitar, mutate: () => quitar.mutate({ id }) }}
      className="size-20 rounded-full object-cover"
    />
  );
}
