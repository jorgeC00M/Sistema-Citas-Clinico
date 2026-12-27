"use client";

import Link from "next/link";
import { useParams, useSearchParams } from "next/navigation";
import { useState } from "react";
import { Ausencias } from "@/components/profesionales/ausencias";
import { EditorHorario } from "@/components/profesionales/editor-horario";
import { FormularioProfesional, FotoProfesional } from "@/components/profesionales/formulario-profesional";
import { Semana } from "@/components/profesionales/semana";
import { ServiciosDeProfesional } from "@/components/profesionales/servicios";
import { Aviso, AvisoError } from "@/components/ui/aviso";
import { Boton } from "@/components/ui/boton";
import { Dialogo } from "@/components/ui/dialogo";
import { ErrorGeneral, Pie } from "@/components/ui/pie";
import { Etiqueta, Tarjeta } from "@/components/ui/tarjeta";
import { useAlGuardar } from "@/lib/al-guardar";
import { type ProfesionalVista, useActivarProfesional, useDesactivarProfesional, useProfesional } from "@/lib/api/generado";
import { cn } from "@/lib/clases";
import { useClinicaActiva } from "@/lib/usar-sesion";
import { t } from "@/textos/es";

const p = t.profesionales;

export default function PaginaProfesional() {
  const { id } = useParams<{ id: string }>();
  const pedida = useSearchParams().get("ver");
  const { data, error } = useProfesional(id);
  const { clinica, puede } = useClinicaActiva();
  if (error) return <AvisoError>{error.message}</AvisoError>;
  if (!data || !clinica) return <p className="text-tenue">{t.cargando}</p>;

  const suyo = (permiso: string) => puede(permiso) && (data.soyYo || clinica.roles.includes("ADMIN"));
  const secciones = [
    { clave: "semana", contenido: <Semana id={id} /> },
    ...(suyo("horarios.configurar") ? [{ clave: "horario", contenido: <EditorHorario id={id} /> }] : []),
    { clave: "ausencias", contenido: <Ausencias id={id} /> },
    { clave: "servicios", contenido: <ServiciosDeProfesional id={id} editable={puede("servicios.gestionar")} /> },
    ...(suyo("profesionales.editar") ? [{ clave: "perfil", contenido: <Perfil profesional={data} /> }] : []),
  ] as { clave: keyof typeof p.secciones; contenido: React.ReactNode }[];
  const actual = secciones.find((s) => s.clave === pedida) ?? secciones[0]!;
  return (
    <>
      <div>
        <Link href="/panel/profesionales" className="text-marca-fuerte inline-flex min-h-11 items-center hover:underline">
          ← {p.pagina}
        </Link>
        <h1 className="text-2xl font-semibold break-words">
          {data.titulo} {data.nombrePublico} {!data.activo && <Etiqueta tono="mal">{p.inactivo}</Etiqueta>}
        </h1>
      </div>
      {data.activo && !data.recibeCitas && <Aviso tono="alerta">{p.ayudaNoRecibe}</Aviso>}
      <nav aria-label={p.partes} className="border-borde -mx-4 flex overflow-x-auto border-b px-4">
        {secciones.map(({ clave }) => (
          <Link
            key={clave}
            href={`?ver=${clave}`}
            aria-current={clave === actual.clave ? "page" : undefined}
            className={cn(
              "text-tenue flex min-h-11 items-center border-b-2 border-transparent px-3 whitespace-nowrap",
              clave === actual.clave && "border-marca text-marca-fuerte font-medium",
            )}
          >
            {p.secciones[clave]}
          </Link>
        ))}
      </nav>
      <Tarjeta>{actual.contenido}</Tarjeta>
      {actual.clave === "perfil" && puede("equipo.gestionar") && <Estado profesional={data} />}
    </>
  );
}

function Perfil({ profesional }: { profesional: ProfesionalVista }) {
  const [guardado, setGuardado] = useState(false);
  return (
    <div className="space-y-6">
      <FotoProfesional profesional={profesional} />
      <FormularioProfesional key={profesional.version} profesional={profesional} alGuardar={() => setGuardado(true)} />
      {guardado && <Aviso tono="exito">{t.guardado}</Aviso>}
    </div>
  );
}

function Estado({ profesional: x }: { profesional: ProfesionalVista }) {
  const [confirmando, setConfirmando] = useState(false);
  const desactivar = useDesactivarProfesional(useAlGuardar(() => setConfirmando(false)));
  const activar = useActivarProfesional(useAlGuardar());
  return (
    <Tarjeta titulo={x.activo ? p.dejarDeAtender : p.inactivo}>
      <p className="text-tenue">{x.activo ? p.ayudaDesactivar : p.ayudaActivar}</p>
      <ErrorGeneral error={activar.error} />
      {x.activo ? (
        <Boton tipo="peligro" onClick={() => setConfirmando(true)}>
          {p.desactivar}
        </Boton>
      ) : (
        <Boton disabled={activar.isPending} onClick={() => activar.mutate({ id: x.id })}>
          {p.activar}
        </Boton>
      )}
      {confirmando && (
        <Dialogo titulo={`${p.desactivar}: ${x.nombrePublico}`} alCerrar={() => setConfirmando(false)}>
          <form
            className="space-y-4"
            onSubmit={(e) => {
              e.preventDefault();
              desactivar.mutate({ id: x.id });
            }}
          >
            <p>{p.ayudaDesactivar}</p>
            <Pie error={desactivar.error} ocupado={desactivar.isPending} texto={p.desactivar} cerrar={() => setConfirmando(false)} />
          </form>
        </Dialogo>
      )}
    </Tarjeta>
  );
}
