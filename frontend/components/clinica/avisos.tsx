"use client";

import Link from "next/link";
import { Aviso, AvisoError } from "@/components/ui/aviso";
import { useReenviarVerificacion, useSituacion, type Yo } from "@/lib/api/generado";
import { fecha } from "@/lib/formato";
import { t } from "@/textos/es";

const SEMANA = 7 * 24 * 3600 * 1000;

/** Lo que la persona debe saber en cualquier pantalla. Los del plan son solo para quien puede resolverlos. */
export function AvisosClinica({ yo, zona }: { yo: Yo; zona: string }) {
  const { data: s, dataUpdatedAt } = useSituacion();
  const reenvio = useReenviarVerificacion();
  const pagaElPlan = yo.permisos.includes("plan.gestionar");
  const pronto = !!s?.vence && new Date(s.vence).getTime() - dataUpdatedAt < SEMANA;
  const plan =
    s?.vence && pagaElPlan
      ? s.suscripcion === "EN_GRACIA"
        ? t.avisos.gracia
        : pronto && (s.suscripcion === "EN_PRUEBA" ? t.avisos.pruebaTermina : t.avisos.vence)
      : false;

  return (
    <>
      {s?.estado === "SUSPENDIDA" && <AvisoError>{t.avisos.suspendida}</AvisoError>}
      {plan && (
        <Aviso tono="alerta">
          {plan} {fecha(s!.vence!, zona)}.{" "}
          <Link href="/panel/configuracion/plan" className="font-medium underline underline-offset-4">
            {t.avisos.verPlan}
          </Link>
        </Aviso>
      )}
      {!yo.emailVerificado && (
        <Aviso tono="alerta">
          {t.avisos.emailSinConfirmar}{" "}
          {reenvio.isSuccess ? (
            t.avisos.reenviado
          ) : (
            <button
              type="button"
              disabled={reenvio.isPending}
              onClick={() => reenvio.mutate()}
              className="cursor-pointer font-medium underline underline-offset-4"
            >
              {t.avisos.reenviar}
            </button>
          )}
          {reenvio.error && <span className="text-error block">{reenvio.error.message}</span>}
        </Aviso>
      )}
    </>
  );
}
