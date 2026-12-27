"use client";

import { CalendarDays, Settings, Stethoscope } from "lucide-react";
import Link from "next/link";
import { usePathname } from "next/navigation";
import { cn } from "@/lib/clases";
import { t } from "@/textos/es";

const paginas = [
  { ruta: "/panel", texto: t.menu.hoy, Icono: CalendarDays, activa: (p: string) => p === "/panel" },
  { ruta: "/panel/profesionales", texto: t.menu.profesionales, Icono: Stethoscope, permiso: "agenda.ver", activa: (p: string) => p.startsWith("/panel/profesionales") },
  {
    ruta: "/panel/configuracion",
    texto: t.menu.configuracion,
    Icono: Settings,
    permiso: "configuracion.organizacion",
    activa: (p: string) => p.startsWith("/panel/configuracion"),
  },
];

/** Abajo en el celular, al alcance del pulgar; arriba en pantallas grandes. */
export function Menu({ permisos }: { permisos: string[] }) {
  const actual = usePathname();
  const visibles = paginas.filter((p) => !p.permiso || permisos.includes(p.permiso));
  if (visibles.length < 2) return null;
  return (
    <nav
      aria-label={t.menu.principal}
      className="border-borde fixed inset-x-0 bottom-0 z-10 flex border-t bg-white pb-[env(safe-area-inset-bottom)] sm:static sm:gap-1 sm:border-0 sm:pb-0"
    >
      {visibles.map(({ ruta, texto, Icono, activa }) => (
        <Link
          key={ruta}
          href={ruta}
          aria-current={activa(actual) ? "page" : undefined}
          className={cn(
            "text-tenue flex min-h-14 flex-1 flex-col items-center justify-center gap-1 text-xs font-medium sm:min-h-11 sm:flex-none sm:flex-row sm:rounded-lg sm:px-3 sm:text-base",
            activa(actual) && "text-marca-fuerte sm:bg-marca-suave",
          )}
        >
          <Icono aria-hidden className="size-5" />
          {texto}
        </Link>
      ))}
    </nav>
  );
}
