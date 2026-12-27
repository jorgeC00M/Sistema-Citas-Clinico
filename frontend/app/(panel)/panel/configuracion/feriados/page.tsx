"use client";

import { useState } from "react";
import { Cierres } from "@/components/profesionales/ausencias";
import { AvisoError } from "@/components/ui/aviso";
import { Opcion, Seleccion } from "@/components/ui/campo";
import { ErrorGeneral } from "@/components/ui/pie";
import { Tarjeta } from "@/components/ui/tarjeta";
import { useAlGuardar } from "@/lib/al-guardar";
import { useAtenderFeriado, useFeriados, useSedes } from "@/lib/api/generado";
import { diaCorto, diaLargo } from "@/lib/formato";
import { hoyEn } from "@/lib/horario";
import { useClinicaActiva } from "@/lib/usar-sesion";
import { t } from "@/textos/es";

const f = t.feriados;

export default function PaginaFeriados() {
  const { zona } = useClinicaActiva();
  const hoy = hoyEn(zona);
  const este = Number(hoy.slice(0, 4));
  const [anio, setAnio] = useState(hoy.slice(5) > "12-25" ? este + 1 : este); // Después de Navidad ya no quedan.
  const { data, error } = useFeriados({ anio });
  const sedes = useSedes();
  const atender = useAtenderFeriado(useAlGuardar());
  const visibles = data?.filter((x) => x.fecha >= hoy);
  const sinDepartamento = sedes.data?.some((s) => s.activa && !s.departamento);
  return (
    <>
      <Tarjeta titulo={f.titulo}>
        <p className="text-tenue">{f.ayuda}</p>
        {sinDepartamento && <AvisoError>{f.sinDepartamento}</AvisoError>}
        <Seleccion etiqueta={f.anio} className="max-w-40" value={anio} onChange={(e) => setAnio(Number(e.target.value))}>
          <option value={este}>{este}</option>
          <option value={este + 1}>{este + 1}</option>
        </Seleccion>
        <ErrorGeneral error={error ?? atender.error} />
        {!visibles && !error && <p className="text-tenue">{t.cargando}</p>}
        {visibles?.length === 0 && <p className="text-tenue">{f.vacio}</p>}
        <div className="grid gap-2 sm:grid-cols-2">
          {visibles?.map((x) => (
            <Opcion
              key={x.id}
              etiqueta={x.nombre}
              ayuda={`${diaLargo(x.fecha)}${x.departamento ? ` · ${t.departamentos[x.departamento]}` : ""}`}
              aria-label={`${f.atendemos} ${x.nombre}, ${diaCorto(x.fecha)}`}
              checked={atender.isPending && atender.variables.id === x.id ? atender.variables.data.atiende : x.atiende}
              disabled={atender.isPending}
              onChange={(e) => atender.mutate({ id: x.id, data: { atiende: e.target.checked } })}
            />
          ))}
        </div>
      </Tarjeta>
      <Tarjeta titulo={f.cierres}>
        <p className="text-tenue">{f.ayudaCierres}</p>
        <Cierres />
      </Tarjeta>
    </>
  );
}
