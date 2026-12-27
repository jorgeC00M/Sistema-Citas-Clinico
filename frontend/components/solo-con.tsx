"use client";

import { AvisoError } from "@/components/ui/aviso";
import { useClinicaActiva } from "@/lib/usar-sesion";
import { t } from "@/textos/es";

/** Evita mostrar una pantalla que no servirá. La protección real está en el servidor. */
export function SoloCon({ permiso, children }: { permiso: string; children: React.ReactNode }) {
  const { yo, puede } = useClinicaActiva();
  if (!yo) return null;
  return puede(permiso) ? <>{children}</> : <AvisoError>{t.configuracion.sinPermiso}</AvisoError>;
}
