"use client";

import { useMutation, useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import { useForm, useWatch } from "react-hook-form";
import { ListaPagos } from "@/components/clinica/pagos";
import { Aviso, AvisoError } from "@/components/ui/aviso";
import { Boton } from "@/components/ui/boton";
import { Campo, Seleccion } from "@/components/ui/campo";
import { Etiqueta, Tarjeta } from "@/components/ui/tarjeta";
import { enviarPago, MAXIMO_BYTES } from "@/lib/api/archivos";
import { getMiSuscripcionQueryKey, type MiSuscripcion, type PagoNuevo, type PlanVista, useMiSuscripcion } from "@/lib/api/generado";
import { bolivianos, fecha } from "@/lib/formato";
import { campos, erroresDe } from "@/lib/formulario";
import { useClinicaActiva } from "@/lib/usar-sesion";
import { t } from "@/textos/es";

const p = t.plan;

export default function PaginaPlan() {
  const { zona } = useClinicaActiva();
  const { data, error } = useMiSuscripcion();
  if (error) return <AvisoError>{error.message}</AvisoError>;
  if (!data) return <p className="text-tenue">{t.cargando}</p>;
  const s = data.suscripcion;
  const actual = data.planes.find((x) => x.codigo === s.plan)!;
  const vence = s.graciaHasta ?? s.fin;
  return (
    <>
      <Tarjeta titulo={p.actual}>
        <div className="flex flex-wrap items-center gap-3">
          <p className="text-xl font-semibold">{actual.nombre}</p>
          <Etiqueta tono={s.estado === "EN_GRACIA" ? "alerta" : "bien"}>{p.estados[s.estado]}</Etiqueta>
        </div>
        {vence && (
          <p className="text-tenue">
            {p.hasta} {fecha(vence, zona)}
          </p>
        )}
        <p>
          {p.uso}: {consumo(data.uso.citasCreadas, actual.maxCitasMes)} {p.citas} · {consumo(data.uso.whatsappEnviados, actual.maxWhatsappMes)}{" "}
          {p.whatsapp}
        </p>
      </Tarjeta>
      <Tarjeta titulo={p.planes}>
        <ul className="grid gap-3 sm:grid-cols-3">
          {data.planes.map((x) => (
            <li key={x.codigo} className="border-borde rounded-lg border p-4">
              <p className="font-semibold">{x.nombre}</p>
              <p>{precio(x)}</p>
              <p className="text-tenue text-sm">
                {x.maxProfesionales == null ? p.sinLimite : x.maxProfesionales} {x.maxProfesionales === 1 ? p.profesional : p.profesionales}
              </p>
            </li>
          ))}
        </ul>
      </Tarjeta>
      <Tarjeta titulo={p.pagar}>
        {data.pagos.some((x) => x.estado === "PENDIENTE") ? <Aviso tono="exito">{p.enRevision}</Aviso> : <Pagar datos={data} />}
      </Tarjeta>
      <Tarjeta titulo={p.pagos}>
        <ListaPagos pagos={data.pagos} zona={zona} />
      </Tarjeta>
    </>
  );
}

const consumo = (usado: number, limite?: number | null) => (limite == null ? `${usado}` : `${usado} ${p.de} ${limite}`);

const precio = (x: PlanVista) =>
  x.precioMensualCentavos === 0 ? p.gratis : `${bolivianos(x.precioMensualCentavos)} ${p.alMes}`;

function Pagar({ datos }: { datos: MiSuscripcion }) {
  const consultas = useQueryClient();
  // Con el plan al día solo se renueva el mismo: cambiarlo antes de tiempo lo hace soporte.
  const dePago = datos.planes.filter(
    (x) => x.precioMensualCentavos > 0 && (datos.suscripcion.estado !== "VIGENTE" || x.codigo === datos.suscripcion.plan),
  );
  const form = useForm<PagoNuevo & { archivo: FileList }>({
    defaultValues: {
      plan: dePago.find((x) => x.codigo === datos.suscripcion.plan)?.codigo ?? dePago[0]?.codigo,
      periodo: "MENSUAL",
      metodo: "QR",
      referencia: "",
    },
  });
  const [errorArchivo, setErrorArchivo] = useState<string>();
  const pagar = useMutation({
    mutationFn: ({ archivo, ...d }: PagoNuevo & { archivo: File }) => enviarPago(d, archivo),
    onSuccess: () => consultas.invalidateQueries({ queryKey: getMiSuscripcionQueryKey() }),
  });
  const [codigo, periodo] = useWatch({ control: form.control, name: ["plan", "periodo"] });
  const elegido = dePago.find((x) => x.codigo === codigo);
  const monto = periodo === "ANUAL" ? elegido?.precioAnualCentavos : elegido?.precioMensualCentavos;
  const campo = campos(form, pagar.error);

  const enviar = form.handleSubmit(({ archivo, ...d }) => {
    const elegidoArchivo = archivo[0];
    const problema = !elegidoArchivo ? p.faltaComprobante : elegidoArchivo.size > MAXIMO_BYTES ? t.miClinica.muyGrande : undefined;
    setErrorArchivo(problema);
    if (!problema) pagar.mutate({ ...d, archivo: elegidoArchivo! });
  });

  return (
    <form noValidate className="space-y-4" onSubmit={enviar}>
      <p className="text-tenue">{p.comoPagar}</p>
      {datos.instrucciones && <p className="bg-fondo rounded-lg p-3 whitespace-pre-line">{datos.instrucciones}</p>}
      <div className="grid gap-4 sm:grid-cols-2">
        <Seleccion etiqueta={p.plan} {...campo("plan")}>
          {dePago.map((x) => (
            <option key={x.codigo} value={x.codigo}>
              {x.nombre}
            </option>
          ))}
        </Seleccion>
        <Seleccion etiqueta={p.periodo} {...campo("periodo")}>
          <option value="MENSUAL">{p.MENSUAL}</option>
          {elegido?.precioAnualCentavos != null && <option value="ANUAL">{p.ANUAL}</option>}
        </Seleccion>
        <Seleccion etiqueta={p.metodo} {...campo("metodo")}>
          <option value="QR">{p.QR}</option>
          <option value="TRANSFERENCIA">{p.TRANSFERENCIA}</option>
        </Seleccion>
        <Campo etiqueta={p.referencia} {...campo("referencia")} />
      </div>
      {monto != null && (
        <p>
          {p.monto}: <strong className="text-lg">{bolivianos(monto)}</strong>
        </p>
      )}
      <Campo
        etiqueta={p.comprobante}
        type="file"
        accept="image/png,image/jpeg,image/webp,application/pdf"
        className="file:text-marca-fuerte py-2 file:mr-3 file:font-medium"
        ayuda={p.ayudaComprobante}
        {...campo("archivo")}
        error={errorArchivo ?? erroresDe(pagar.error).archivo}
      />
      {pagar.error && Object.keys(erroresDe(pagar.error)).length === 0 && <AvisoError>{pagar.error.message}</AvisoError>}
      <Boton type="submit" disabled={pagar.isPending}>
        {pagar.isPending ? p.enviando : p.enviar}
      </Boton>
    </form>
  );
}
