"use client";

import Link from "next/link";
import { useState } from "react";
import { FormularioProfesional } from "@/components/profesionales/formulario-profesional";
import { Aviso, AvisoError } from "@/components/ui/aviso";
import { Boton } from "@/components/ui/boton";
import { Grupo, Opcion } from "@/components/ui/campo";
import { Dialogo } from "@/components/ui/dialogo";
import { Pie } from "@/components/ui/pie";
import { ImagenRemota } from "@/components/ui/subir-imagen";
import { Etiqueta, Tarjeta } from "@/components/ui/tarjeta";
import { useAlGuardar } from "@/lib/al-guardar";
import { getFotoUrl, type ProfesionalVista, useEspecialidades, usePreferirProfesionales, useProfesionales } from "@/lib/api/generado";
import { erroresDe } from "@/lib/formulario";
import { useClinicaActiva } from "@/lib/usar-sesion";
import { t } from "@/textos/es";

const p = t.profesionales;

export default function PaginaProfesionales() {
  const { data, error } = useProfesionales();
  const especialidades = useEspecialidades();
  const { clinica, puede } = useClinicaActiva();
  const [creando, setCreando] = useState(false);
  if (error) return <AvisoError>{error.message}</AvisoError>;
  if (!data) return <p className="text-tenue">{t.cargando}</p>;
  const gestiona = puede("equipo.gestionar");
  // Quien solo atiende maneja su propia agenda.
  const visibles = gestiona || clinica?.roles.includes("RECEPCION") ? data.profesionales : data.profesionales.filter((x) => x.soyYo);
  return (
    <>
      <div className="flex flex-wrap items-center justify-between gap-3">
        <h1 className="text-2xl font-semibold">{p.pagina}</h1>
        {gestiona && <Boton onClick={() => setCreando(true)}>{p.agregar}</Boton>}
      </div>
      {gestiona && data.elegir != null && <Elegir key={data.elegir} maximo={data.elegir} profesionales={data.profesionales.filter((x) => x.activo)} />}
      {visibles.length === 0 && (
        <Tarjeta>
          <p className="text-tenue">{gestiona ? p.vacio : p.vacioEquipo}</p>
        </Tarjeta>
      )}
      <ul className="grid gap-4 sm:grid-cols-2">
        {visibles.map((x) => (
          <li key={x.id}>
            <Link href={`/panel/profesionales/${x.id}`} className="border-borde hover:border-marca flex h-full items-center gap-4 rounded-xl border bg-white p-4">
              <Retrato profesional={x} />
              <span className="min-w-0 space-y-1">
                <span className="block font-semibold break-words">
                  {x.titulo} {x.nombrePublico}
                </span>
                <span className="text-tenue block text-sm">
                  {x.especialidades.map((c) => especialidades.data?.find((e) => e.codigo === c)?.nombre).filter(Boolean).join(", ") || p.faltaPerfil}
                </span>
                {!x.activo ? <Etiqueta tono="mal">{p.inactivo}</Etiqueta> : !x.recibeCitas && <Etiqueta tono="alerta">{p.noRecibe}</Etiqueta>}
              </span>
            </Link>
          </li>
        ))}
      </ul>
      {creando && (
        <Dialogo titulo={p.agregar} alCerrar={() => setCreando(false)}>
          <p className="text-tenue text-sm">{p.ayudaAgregar}</p>
          <FormularioProfesional alGuardar={() => setCreando(false)} cerrar={() => setCreando(false)} />
        </Dialogo>
      )}
    </>
  );
}

function Retrato({ profesional: x }: { profesional: ProfesionalVista }) {
  if (x.tieneFoto) return <ImagenRemota url={getFotoUrl(x.id)} descripcion="" className="size-14 shrink-0 rounded-full object-cover" />;
  const iniciales = x.nombrePublico.split(/\s+/).slice(0, 2).map((n) => n[0]).join("");
  return (
    <span aria-hidden style={{ backgroundColor: x.color }} className="grid size-14 shrink-0 place-items-center rounded-full font-semibold text-white uppercase">
      {iniciales}
    </span>
  );
}

/** El plan admite menos profesionales de los que hay (PLT-08). */
function Elegir({ maximo, profesionales }: { maximo: number; profesionales: ProfesionalVista[] }) {
  const [elegidos, setElegidos] = useState(profesionales.filter((x) => x.preferente).map((x) => x.id));
  const [guardado, setGuardado] = useState(false);
  const preferir = usePreferirProfesionales(useAlGuardar(() => setGuardado(true)));
  return (
    <Tarjeta titulo={p.elige}>
      <p>{p.ayudaElige}</p>
      <form
        className="space-y-4"
        onSubmit={(e) => {
          e.preventDefault();
          preferir.mutate({ data: { profesionales: elegidos } });
        }}
      >
        <Grupo titulo={`${p.hasta} ${maximo}`} error={erroresDe(preferir.error).profesionales}>
          {profesionales.map((x) => (
            <Opcion
              key={x.id}
              etiqueta={x.nombrePublico}
              checked={elegidos.includes(x.id)}
              disabled={!elegidos.includes(x.id) && elegidos.length >= maximo}
              onChange={(e) => setElegidos(e.target.checked ? [...elegidos, x.id] : elegidos.filter((i) => i !== x.id))}
            />
          ))}
        </Grupo>
        {guardado && <Aviso tono="exito">{t.guardado}</Aviso>}
        <Pie error={preferir.error} ocupado={preferir.isPending} />
      </form>
    </Tarjeta>
  );
}
