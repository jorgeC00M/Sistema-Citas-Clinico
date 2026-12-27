"use client";

import { Circle, CircleCheck } from "lucide-react";
import Link from "next/link";
import { Boton } from "@/components/ui/boton";
import { Tarjeta } from "@/components/ui/tarjeta";
import { usePasosIniciales, useSituacion } from "@/lib/api/generado";
import { useClinicaActiva } from "@/lib/usar-sesion";
import { t } from "@/textos/es";

export default function Panel() {
  const { yo, clinica, puede } = useClinicaActiva();
  const situacion = useSituacion();
  const administra = puede("configuracion.organizacion");
  const pasos = usePasosIniciales({ query: { enabled: administra } });
  if (!yo || !clinica) return null;
  const lista =
    administra && situacion.data && pasos.data
      ? [situacion.data.datosCompletos, pasos.data.sede, pasos.data.profesional, pasos.data.servicios, pasos.data.horario]
      : [];
  const falta = lista.includes(false);
  return (
    <>
      <div>
        <h1 className="text-2xl font-semibold">
          {t.panel.saludo} {yo.nombre}
        </h1>
        <p className="text-tenue">{clinica.roles.map((r) => t.roles[r]).join(" y ")}</p>
      </div>
      {falta && (
        <Tarjeta titulo={t.avisos.faltanPasos}>
          <ol className="space-y-1">
            {lista.map((listo, i) => (
              <li key={i}>
                <Link href={`/panel/bienvenida?paso=${i + 1}`} className="hover:bg-fondo flex min-h-11 items-center gap-3 rounded-lg px-2">
                  {listo ? <CircleCheck aria-hidden className="text-marca size-5" /> : <Circle aria-hidden className="text-tenue size-5" />}
                  <span className={listo ? "text-tenue" : "font-medium"}>{t.avisos.pasos[i]}</span>
                  <span className="sr-only">{listo ? t.avisos.hecho : t.avisos.pendiente}</span>
                </Link>
              </li>
            ))}
          </ol>
          <Boton asChild>
            <Link href={`/panel/bienvenida?paso=${lista.indexOf(false) + 1}`}>{t.avisos.completar}</Link>
          </Boton>
        </Tarjeta>
      )}
      {!falta && (
        <Tarjeta titulo={t.panel.vacioTitulo}>
          <p className="text-tenue">{t.panel.vacio}</p>
        </Tarjeta>
      )}
    </>
  );
}
