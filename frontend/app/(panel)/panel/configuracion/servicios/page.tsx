"use client";

import { useState } from "react";
import { ElegirPlantillas, FormularioServicio, resumen } from "@/components/profesionales/servicios";
import { AvisoError } from "@/components/ui/aviso";
import { Boton } from "@/components/ui/boton";
import { Dialogo } from "@/components/ui/dialogo";
import { ErrorGeneral } from "@/components/ui/pie";
import { Etiqueta, Tarjeta } from "@/components/ui/tarjeta";
import { useAlGuardar } from "@/lib/al-guardar";
import { type ServicioVista, useActivarServicio, useDesactivarServicio, useServicios } from "@/lib/api/generado";
import { t } from "@/textos/es";

const s = t.servicios;

export default function PaginaServicios() {
  const { data, error } = useServicios();
  const [abierto, setAbierto] = useState<ServicioVista | "nuevo" | "sugeridos" | null>(null);
  const activar = useActivarServicio(useAlGuardar());
  const desactivar = useDesactivarServicio(useAlGuardar());
  const cerrar = () => setAbierto(null);
  if (error) return <AvisoError>{error.message}</AvisoError>;
  if (!data) return <p className="text-tenue">{t.cargando}</p>;
  return (
    <Tarjeta titulo={s.titulo}>
      {data.length === 0 && <p className="text-tenue">{s.vacio}</p>}
      <ErrorGeneral error={activar.error ?? desactivar.error} />
      <ul className="divide-borde divide-y">
        {data.map((x) => (
          <li key={x.id} className="flex flex-wrap items-center gap-x-4 gap-y-2 py-3">
            <div className="min-w-0 flex-1 basis-56">
              <p className="font-medium break-words">{x.nombre}</p>
              <p className="text-tenue text-sm">{resumen(x.duracionMin, x.precioCentavos)}</p>
              {!x.activo && <Etiqueta tono="mal">{s.inactivo}</Etiqueta>}{" "}
              {x.activo && x.profesionales.length === 0 && <Etiqueta tono="alerta">{s.nadie}</Etiqueta>}{" "}
              {x.activo && !x.visibleOnline && <Etiqueta>{s.soloPersonal}</Etiqueta>}
            </div>
            <div className="flex flex-wrap gap-2">
              <Boton tipo="secundario" aria-label={`${t.editar}: ${x.nombre}`} onClick={() => setAbierto(x)}>
                {t.editar}
              </Boton>
              <Boton
                tipo={x.activo ? "peligro" : "secundario"}
                aria-label={`${x.activo ? s.desactivar : s.activar}: ${x.nombre}`}
                disabled={activar.isPending || desactivar.isPending}
                onClick={() => (x.activo ? desactivar : activar).mutate({ id: x.id })}
              >
                {x.activo ? s.desactivar : s.activar}
              </Boton>
            </div>
          </li>
        ))}
      </ul>
      <div className="flex flex-wrap gap-3">
        <Boton onClick={() => setAbierto("sugeridos")}>{s.verSugeridos}</Boton>
        <Boton tipo="secundario" onClick={() => setAbierto("nuevo")}>
          {s.crear}
        </Boton>
      </div>
      {abierto && (
        <Dialogo titulo={abierto === "sugeridos" ? s.verSugeridos : abierto === "nuevo" ? s.crear : abierto.nombre} alCerrar={cerrar}>
          {abierto === "sugeridos" ? (
            <ElegirPlantillas alGuardar={cerrar} cerrar={cerrar} />
          ) : (
            <FormularioServicio servicio={abierto === "nuevo" ? undefined : abierto} alGuardar={cerrar} cerrar={cerrar} />
          )}
        </Dialogo>
      )}
    </Tarjeta>
  );
}
