"use client";

import { ChevronLeft, ChevronRight } from "lucide-react";
import { useState } from "react";
import { AvisoError } from "@/components/ui/aviso";
import { Boton } from "@/components/ui/boton";
import { Etiqueta } from "@/components/ui/tarjeta";
import { useDisponibilidadEfectiva, useSedes, useServicios } from "@/lib/api/generado";
import { diaCorto, diaLargo } from "@/lib/formato";
import { hoyEn, lunesDe, sumarDias } from "@/lib/horario";
import { useClinicaActiva } from "@/lib/usar-sesion";
import { t } from "@/textos/es";

const h = t.horarios;

/** Cómo queda la semana con vacaciones, feriados y horas extra (04 §6). */
export function Semana({ id }: { id: string }) {
  const { zona } = useClinicaActiva();
  const hoy = hoyEn(zona);
  const [lunes, setLunes] = useState(() => lunesDe(hoy));
  const { data, error } = useDisponibilidadEfectiva(id, { desde: lunes });
  const sedes = useSedes();
  const servicios = useServicios();
  const variasSedes = (sedes.data?.filter((s) => s.activa).length ?? 0) > 1;
  return (
    <div className="space-y-4">
      <p className="text-tenue text-sm">{h.ayudaSemana}</p>
      <div className="flex items-center justify-between gap-2">
        <Boton tipo="secundario" aria-label={h.anterior} onClick={() => setLunes(sumarDias(lunes, -7))}>
          <ChevronLeft aria-hidden className="size-5" />
        </Boton>
        <p aria-live="polite" className="text-center font-medium">
          {diaCorto(lunes)} – {diaCorto(sumarDias(lunes, 6))}
        </p>
        <Boton tipo="secundario" aria-label={h.siguiente} onClick={() => setLunes(sumarDias(lunes, 7))}>
          <ChevronRight aria-hidden className="size-5" />
        </Boton>
      </div>
      {error && <AvisoError>{error.message}</AvisoError>}
      {!data && !error && <p className="text-tenue">{t.cargando}</p>}
      <ul className="divide-borde divide-y">
        {data?.map((d) => (
          <li key={d.fecha} className="grid gap-1 py-3 sm:grid-cols-[14rem_1fr]">
            <p className="font-medium first-letter:uppercase">
              {diaLargo(d.fecha)} {d.fecha === hoy && <Etiqueta tono="bien">{t.menu.hoy}</Etiqueta>}
            </p>
            <div className="space-y-1">
              {d.feriado && <Etiqueta tono="alerta">{d.feriado}</Etiqueta>}
              {d.tramos.length === 0 && <p className="text-tenue">{h.noAtiende}</p>}
              {d.tramos.map((x) => (
                <p key={x.inicio}>
                  {x.inicio}–{x.fin}
                  <span className="text-tenue text-sm">
                    {[
                      variasSedes && sedes.data?.find((s) => s.id === x.sedeId)?.nombre,
                      x.modalidad !== "AMBAS" && t.modalidades[x.modalidad],
                      x.servicios.map((s) => servicios.data?.find((y) => y.id === s)?.nombre).join(", "),
                    ]
                      .filter(Boolean)
                      .map((texto) => ` · ${texto}`)}
                  </span>
                </p>
              ))}
            </div>
          </li>
        ))}
      </ul>
    </div>
  );
}
