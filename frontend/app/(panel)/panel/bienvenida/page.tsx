"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { DatosClinica } from "@/components/clinica/datos";
import { LogoClinica } from "@/components/clinica/logo";
import { SoloCon } from "@/components/solo-con";
import { Boton } from "@/components/ui/boton";
import { t } from "@/textos/es";

/** Paso 1 del asistente inicial (PLT-18). Los siguientes llegan con sus módulos. */
export default function Bienvenida() {
  const router = useRouter();
  return (
    <SoloCon permiso="configuracion.organizacion">
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div>
          <h1 className="text-2xl font-semibold">{t.bienvenida.titulo}</h1>
          <p className="text-tenue mt-1">{t.bienvenida.ayuda}</p>
        </div>
        <Boton asChild tipo="enlace">
          <Link href="/panel">{t.bienvenida.omitir}</Link>
        </Boton>
      </div>
      <LogoClinica />
      <DatosClinica alGuardar={() => router.push("/panel")} />
    </SoloCon>
  );
}
