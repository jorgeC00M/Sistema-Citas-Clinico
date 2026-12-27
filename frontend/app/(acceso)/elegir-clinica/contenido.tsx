"use client";

import { useMutation } from "@tanstack/react-query";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { useEffect } from "react";
import { EstadoSesion } from "@/components/estado-sesion";
import { AvisoError } from "@/components/ui/aviso";
import { Boton } from "@/components/ui/boton";
import { useAccionesSesion, useSesion } from "@/lib/usar-sesion";
import { t } from "@/textos/es";

export function ElegirClinica() {
  const router = useRouter();
  const { yo, error, reintentar } = useSesion();
  const { cambiarClinica, cerrar } = useAccionesSesion();
  const cambio = useMutation({ mutationFn: cambiarClinica });
  const salida = useMutation({ mutationFn: cerrar });

  const vaASoporte = yo?.superadmin === true && yo.clinicas.length === 0;
  useEffect(() => {
    if (vaASoporte) router.replace("/admin-plataforma");
  }, [vaASoporte, router]);

  if (!yo || vaASoporte) return <EstadoSesion error={error} reintentar={reintentar} />;
  return (
    <>
      {yo.clinicas.length === 0 ? (
        <div className="space-y-2">
          <h1 className="text-2xl font-semibold">{t.clinica.ningunaTitulo}</h1>
          <p className="text-tenue">{t.clinica.ninguna}</p>
          <p className="font-medium break-all">{yo.email}</p>
        </div>
      ) : (
        <h1 className="text-2xl font-semibold">{t.clinica.titulo}</h1>
      )}
      {cambio.error && <AvisoError>{cambio.error.message}</AvisoError>}
      <ul className="space-y-3">
        {yo.clinicas.map((clinica) => (
          <li key={clinica.id}>
            <button
              type="button"
              disabled={cambio.isPending}
              onClick={() => cambio.mutate(clinica.id)}
              className="border-borde hover:border-marca hover:bg-marca-suave block min-h-16 w-full cursor-pointer rounded-lg border px-4 py-3 text-left transition-colors disabled:opacity-60"
            >
              <span className="block font-medium">{clinica.nombre}</span>
              <span className="text-tenue block text-sm">{clinica.roles.map((r) => t.roles[r]).join(" y ")}</span>
            </button>
          </li>
        ))}
      </ul>
      {yo.superadmin && (
        <Boton asChild tipo="secundario" ancho="completo">
          <Link href="/admin-plataforma">{t.soporte.titulo}</Link>
        </Boton>
      )}
      <Boton tipo="enlace" disabled={salida.isPending} onClick={() => salida.mutate()}>
        {t.salir}
      </Boton>
    </>
  );
}
