"use client";

import Link from "next/link";
import { Boton } from "@/components/ui/boton";
import { Tarjeta } from "@/components/ui/tarjeta";
import { useSituacion } from "@/lib/api/generado";
import { useClinicaActiva } from "@/lib/usar-sesion";
import { t } from "@/textos/es";

export default function Panel() {
  const { yo, clinica, puede } = useClinicaActiva();
  const situacion = useSituacion();
  if (!yo || !clinica) return null;
  const faltanDatos = situacion.data?.datosCompletos === false && puede("configuracion.organizacion");
  return (
    <>
      <div>
        <h1 className="text-2xl font-semibold">
          {t.panel.saludo} {yo.nombre}
        </h1>
        <p className="text-tenue">{clinica.roles.map((r) => t.roles[r]).join(" y ")}</p>
      </div>
      {faltanDatos && (
        <Tarjeta titulo={t.avisos.faltanDatos}>
          <p className="text-tenue">{t.avisos.faltanDatosAyuda}</p>
          <Boton asChild>
            <Link href="/panel/bienvenida">{t.avisos.completar}</Link>
          </Boton>
        </Tarjeta>
      )}
      <Tarjeta titulo={t.panel.vacioTitulo}>
        <p className="text-tenue">{t.panel.vacio}</p>
      </Tarjeta>
    </>
  );
}
