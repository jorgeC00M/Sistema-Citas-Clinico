"use client";

import { useState } from "react";
import { FormularioSede } from "@/components/profesionales/formulario-sede";
import { AvisoError } from "@/components/ui/aviso";
import { Boton } from "@/components/ui/boton";
import { Dialogo } from "@/components/ui/dialogo";
import { ErrorGeneral } from "@/components/ui/pie";
import { Etiqueta, Tarjeta } from "@/components/ui/tarjeta";
import { useAlGuardar } from "@/lib/al-guardar";
import { type SedeVista, useActivarSede, useDesactivarSede, useSedes } from "@/lib/api/generado";
import { t } from "@/textos/es";

const s = t.sedes;

export default function PaginaSedes() {
  const { data, error } = useSedes();
  const [abierta, setAbierta] = useState<SedeVista | "nueva" | null>(null);
  const activar = useActivarSede(useAlGuardar());
  const desactivar = useDesactivarSede(useAlGuardar());
  const cerrar = () => setAbierta(null);
  if (error) return <AvisoError>{error.message}</AvisoError>;
  if (!data) return <p className="text-tenue">{t.cargando}</p>;
  return (
    <Tarjeta titulo={s.titulo}>
      <ErrorGeneral error={activar.error ?? desactivar.error} />
      <ul className="divide-borde divide-y">
        {data.map((x) => (
          <li key={x.id} className="flex flex-wrap items-center gap-x-4 gap-y-2 py-3">
            <div className="min-w-0 flex-1 basis-56">
              <p className="font-medium">
                {x.nombre} {!x.activa && <Etiqueta tono="mal">{s.inactiva}</Etiqueta>}
              </p>
              <p className="text-tenue text-sm">{x.direccion ? `${x.direccion}, ${x.ciudad}` : s.faltaDireccion}</p>
            </div>
            <div className="flex flex-wrap gap-2">
              <Boton tipo="secundario" aria-label={`${t.editar}: ${x.nombre}`} onClick={() => setAbierta(x)}>
                {t.editar}
              </Boton>
              {x.activa
                ? data.filter((y) => y.activa).length > 1 && (
                    <Boton
                      tipo="peligro"
                      disabled={desactivar.isPending}
                      onClick={() => {
                        activar.reset();
                        desactivar.mutate({ id: x.id });
                      }}
                    >
                      {s.desactivar}
                    </Boton>
                  )
                : (
                    <Boton
                      tipo="secundario"
                      disabled={activar.isPending}
                      onClick={() => {
                        desactivar.reset();
                        activar.mutate({ id: x.id });
                      }}
                    >
                      {s.activar}
                    </Boton>
                  )}
            </div>
          </li>
        ))}
      </ul>
      <Boton onClick={() => setAbierta("nueva")}>{s.agregar}</Boton>
      {abierta && (
        <Dialogo titulo={abierta === "nueva" ? s.agregar : abierta.nombre} alCerrar={cerrar}>
          <FormularioSede sede={abierta === "nueva" ? undefined : abierta} alGuardar={cerrar} cerrar={cerrar} />
        </Dialogo>
      )}
    </Tarjeta>
  );
}
