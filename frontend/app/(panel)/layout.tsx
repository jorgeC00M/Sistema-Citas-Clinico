"use client";

import { useMutation } from "@tanstack/react-query";
import { useRouter } from "next/navigation";
import { useEffect } from "react";
import { AvisosClinica } from "@/components/clinica/avisos";
import { EstadoSesion } from "@/components/estado-sesion";
import { Menu } from "@/components/menu";
import { AvisoError } from "@/components/ui/aviso";
import { Boton } from "@/components/ui/boton";
import { useAccionesSesion, useSesion } from "@/lib/usar-sesion";
import { t } from "@/textos/es";

export default function DisenoPanel({ children }: { children: React.ReactNode }) {
  const router = useRouter();
  const { yo, error, reintentar } = useSesion();
  const { cambiarClinica, cerrar } = useAccionesSesion();
  const cambio = useMutation({ mutationFn: cambiarClinica });
  const salida = useMutation({ mutationFn: cerrar });
  const clinica = yo?.clinicas.find((c) => c.id === yo.clinicaActivaId);
  const faltaElegir = !!yo && !clinica;

  useEffect(() => {
    if (faltaElegir) router.replace("/elegir-clinica");
  }, [faltaElegir, router]);

  if (!yo || !clinica) return <EstadoSesion error={error} reintentar={reintentar} />;
  const fallo = cambio.error ?? salida.error;
  return (
    <>
      <header className="border-borde border-b bg-white">
        <div className="mx-auto flex max-w-5xl flex-wrap items-center gap-x-4 gap-y-2 px-4 py-3">
          <div className="min-w-0 flex-1">
            {yo.clinicas.length > 1 ? (
              <select
                aria-label={t.clinica.cambiar}
                value={clinica.id}
                disabled={cambio.isPending}
                onChange={(e) => cambio.mutate(e.target.value)}
                className="border-borde min-h-11 w-full max-w-xs rounded-lg border bg-white px-3 font-semibold"
              >
                {yo.clinicas.map((c) => (
                  <option key={c.id} value={c.id}>
                    {c.nombre}
                  </option>
                ))}
              </select>
            ) : (
              <p className="truncate font-semibold">{clinica.nombre}</p>
            )}
          </div>
          <Menu permisos={yo.permisos} />
          <Boton tipo="secundario" disabled={salida.isPending} onClick={() => salida.mutate()}>
            {t.salir}
          </Boton>
        </div>
      </header>
      <main className="mx-auto max-w-5xl space-y-6 px-4 pt-6 pb-24 sm:py-8">
        <AvisosClinica yo={yo} zona={clinica.zonaHoraria} />
        {fallo && <AvisoError>{fallo.message}</AvisoError>}
        {children}
      </main>
    </>
  );
}
