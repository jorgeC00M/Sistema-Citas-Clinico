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

export default function DisenoSoporte({ children }: { children: React.ReactNode }) {
  const router = useRouter();
  const { yo, error, reintentar } = useSesion();
  const { cerrar } = useAccionesSesion();
  const salida = useMutation({ mutationFn: cerrar });
  // Solo sin clínica activa: el acceso de soporte y el de una clínica nunca se mezclan.
  const afuera = !!yo && (!yo.superadmin || yo.clinicaActivaId != null);

  useEffect(() => {
    if (afuera) router.replace("/panel");
  }, [afuera, router]);

  if (!yo || afuera) return <EstadoSesion error={error} reintentar={reintentar} />;
  return (
    <>
      <header className="border-borde border-b bg-white">
        <div className="mx-auto flex max-w-5xl items-center gap-4 px-4 py-3">
          <Link href="/admin-plataforma" className="min-w-0 flex-1 font-semibold">
            {t.soporte.titulo}
          </Link>
          <Boton tipo="secundario" disabled={salida.isPending} onClick={() => salida.mutate()}>
            {t.salir}
          </Boton>
        </div>
      </header>
      <main className="mx-auto max-w-5xl space-y-6 px-4 py-6 sm:py-8">
        {salida.error && <AvisoError>{salida.error.message}</AvisoError>}
        {children}
      </main>
    </>
  );
}
