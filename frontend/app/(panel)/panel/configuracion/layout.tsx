"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import { SoloCon } from "@/components/solo-con";
import { cn } from "@/lib/clases";
import { t } from "@/textos/es";

const BASE = "/panel/configuracion";
const s = t.configuracion.secciones;
const secciones = [
  [BASE, s.clinica],
  [`${BASE}/sedes`, s.sedes],
  [`${BASE}/servicios`, s.servicios],
  [`${BASE}/feriados`, s.feriados],
  [`${BASE}/equipo`, s.equipo],
  [`${BASE}/reservas`, s.reservas],
  [`${BASE}/plan`, s.plan],
  [`${BASE}/actividad`, s.actividad],
] as const;

export default function DisenoConfiguracion({ children }: { children: React.ReactNode }) {
  const actual = usePathname();
  return (
    <SoloCon permiso="configuracion.organizacion">
      <h1 className="text-2xl font-semibold">{t.configuracion.titulo}</h1>
      <nav aria-label={t.configuracion.titulo} className="border-borde -mx-4 flex overflow-x-auto border-b px-4">
        {secciones.map(([ruta, texto]) => (
          <Link
            key={ruta}
            href={ruta}
            aria-current={actual === ruta ? "page" : undefined}
            className={cn(
              "text-tenue flex min-h-11 items-center border-b-2 border-transparent px-3 whitespace-nowrap",
              actual === ruta && "border-marca text-marca-fuerte font-medium",
            )}
          >
            {texto}
          </Link>
        ))}
      </nav>
      {children}
    </SoloCon>
  );
}
