import { Etiqueta } from "@/components/ui/tarjeta";
import type { PagoVista } from "@/lib/api/generado";
import { bolivianos, fecha } from "@/lib/formato";
import { t } from "@/textos/es";

const tonos = { PENDIENTE: "alerta", CONFIRMADO: "bien", RECHAZADO: "mal" } as const;

export function ListaPagos({ pagos, zona, acciones }: { pagos: PagoVista[]; zona?: string; acciones?: (pago: PagoVista) => React.ReactNode }) {
  if (pagos.length === 0) return <p className="text-tenue">{t.plan.sinPagos}</p>;
  return (
    <ul className="divide-borde divide-y">
      {pagos.map((p) => (
        <li key={p.id} className="space-y-2 py-3">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <p className="font-medium">
              {bolivianos(p.montoCentavos)} · {t.plan[p.periodo]}
            </p>
            <Etiqueta tono={tonos[p.estado]}>{t.plan.pagosEstado[p.estado]}</Etiqueta>
          </div>
          <p className="text-tenue text-sm">
            {fecha(p.creadoEn, zona)} · {t.plan[p.metodo]}
            {p.referencia && ` · ${p.referencia}`}
          </p>
          {p.motivoRechazo && <p className="text-error text-sm">{p.motivoRechazo}</p>}
          {acciones?.(p)}
        </li>
      ))}
    </ul>
  );
}
