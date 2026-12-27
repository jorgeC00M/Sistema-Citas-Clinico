"use client";

import { useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import { useForm } from "react-hook-form";
import { Guardado } from "@/components/clinica/datos";
import { AvisoError } from "@/components/ui/aviso";
import { Boton } from "@/components/ui/boton";
import { Campo, Opcion, Seleccion } from "@/components/ui/campo";
import { Tarjeta } from "@/components/ui/tarjeta";
import {
  EdicionReglasIntervaloSlotsMin,
  type EdicionReglas,
  getReglasQueryKey,
  type Reglas,
  useCambiarReglas,
  useReglas,
} from "@/lib/api/generado";
import { campos, erroresDe } from "@/lib/formulario";
import { t } from "@/textos/es";

export default function PaginaReservas() {
  const { data, error } = useReglas();
  const [guardado, setGuardado] = useState(false);
  if (error) return <AvisoError>{error.message}</AvisoError>;
  if (!data) return <p className="text-tenue">{t.cargando}</p>;
  return (
    <>
      <p className="text-tenue">{t.reglas.pronto}</p>
      <Formulario key={data.version} reglas={data} alGuardar={() => setGuardado(true)} />
      <Guardado visible={guardado} />
    </>
  );
}

const NUMEROS = [
  "anticipacionMinimaMin",
  "anticipacionMaximaDias",
  "intervaloSlotsMin",
  "respuestaSolicitudHoras",
  "respuestaMinimaAntesHoras",
  "cancelacionMinimaHoras",
  "maxReprogramaciones",
  "bloqueoTrasInasistencias",
  "trasladoMinimoMin",
] as const;

function Formulario({ reglas, alGuardar }: { reglas: Reglas; alGuardar: () => void }) {
  const r = t.reglas;
  const consultas = useQueryClient();
  const form = useForm({ defaultValues: reglas });
  const guardar = useCambiarReglas({
    mutation: {
      onSuccess: (nuevas) => {
        consultas.setQueryData(getReglasQueryKey(), nuevas);
        alGuardar();
      },
    },
  });
  const campo = campos(form, guardar.error);
  const enviar = form.handleSubmit((d) => {
    const numeros = Object.fromEntries(NUMEROS.map((n) => [n, Number(d[n])]));
    guardar.mutate({ data: { ...d, ...numeros } as unknown as EdicionReglas });
  });
  const numero = { type: "number", inputMode: "numeric", min: 0 } as const;

  return (
    <form noValidate className="space-y-6" onSubmit={enviar}>
      <Tarjeta titulo={r.online}>
        <Opcion etiqueta={r.activa} {...form.register("reservaOnlineActiva")} />
        <Opcion etiqueta={r.aprobacion} {...form.register("requiereAprobacion")} />
        <div className="grid items-end gap-4 sm:grid-cols-2">
          <Campo etiqueta={r.anticipacionMinima} {...numero} {...campo("anticipacionMinimaMin")} />
          <Campo etiqueta={r.anticipacionMaxima} {...numero} {...campo("anticipacionMaximaDias")} />
          <Seleccion etiqueta={r.intervalo} {...campo("intervaloSlotsMin")}>
            {Object.values(EdicionReglasIntervaloSlotsMin).map((v) => (
              <option key={v} value={v}>
                {v} {r.minutos}
              </option>
            ))}
          </Seleccion>
          <Campo etiqueta={r.respuestaHoras} {...numero} {...campo("respuestaSolicitudHoras")} />
          <Campo etiqueta={r.respuestaAntes} {...numero} {...campo("respuestaMinimaAntesHoras")} />
        </div>
      </Tarjeta>
      <Tarjeta titulo={r.cambios}>
        <div className="grid items-end gap-4 sm:grid-cols-2">
          <Campo etiqueta={r.cancelacion} {...numero} {...campo("cancelacionMinimaHoras")} />
          <Campo etiqueta={r.reprogramaciones} {...numero} {...campo("maxReprogramaciones")} />
        </div>
      </Tarjeta>
      <Tarjeta titulo={r.inasistencias}>
        <div className="grid items-end gap-4 sm:grid-cols-2">
          <Campo etiqueta={r.trasInasistencias} {...numero} {...campo("bloqueoTrasInasistencias")} />
          <Seleccion etiqueta={r.accion} {...campo("accionBloqueo")}>
            <option value="EXIGIR_ADELANTO">{r.EXIGIR_ADELANTO}</option>
            <option value="BLOQUEAR_ONLINE">{r.BLOQUEAR_ONLINE}</option>
          </Seleccion>
        </div>
      </Tarjeta>
      <Tarjeta titulo={r.agenda}>
        <div className="grid items-start gap-4 sm:grid-cols-2">
          <Seleccion etiqueta={r.hora} {...campo("formatoHora")}>
            <option value="H24">{r.H24}</option>
            <option value="H12">{r.H12}</option>
          </Seleccion>
          <Campo etiqueta={r.traslado} ayuda={r.ayudaTraslado} {...numero} {...campo("trasladoMinimoMin")} />
        </div>
      </Tarjeta>
      {guardar.error && Object.keys(erroresDe(guardar.error)).length === 0 && <AvisoError>{guardar.error.message}</AvisoError>}
      <Boton type="submit" disabled={guardar.isPending}>
        {guardar.isPending ? t.guardando : t.guardar}
      </Boton>
    </form>
  );
}
