"use client";

import { useSesion } from "@/lib/usar-sesion";
import { t } from "@/textos/es";

export default function Panel() {
  const { yo } = useSesion();
  const clinica = yo?.clinicas.find((c) => c.id === yo.clinicaActivaId);
  if (!yo || !clinica) return null;
  return (
    <>
      <div>
        <h1 className="text-2xl font-semibold">
          {t.panel.saludo} {yo.nombre}
        </h1>
        <p className="text-tenue">{clinica.roles.map((r) => t.roles[r]).join(" y ")}</p>
      </div>
      <section className="border-borde rounded-xl border bg-white p-6">
        <h2 className="font-semibold">{t.panel.vacioTitulo}</h2>
        <p className="text-tenue mt-1">{t.panel.vacio}</p>
      </section>
    </>
  );
}
