"use client";

import { useMutation, useQueryClient } from "@tanstack/react-query";
import Link from "next/link";
import { useParams } from "next/navigation";
import { useCallback, useState } from "react";
import { useForm } from "react-hook-form";
import { Imagen } from "@/components/ui/subir-imagen";
import { ListaPagos } from "@/components/clinica/pagos";
import { Aviso, AvisoError } from "@/components/ui/aviso";
import { Boton } from "@/components/ui/boton";
import { Campo, Seleccion } from "@/components/ui/campo";
import { Dialogo } from "@/components/ui/dialogo";
import { Etiqueta, Tarjeta } from "@/components/ui/tarjeta";
import {
  cambiarPlan,
  confirmarPago,
  type DetalleClinica,
  extenderPrueba,
  getComprobanteUrl,
  reactivarClinica,
  rechazarPago,
  suspenderClinica,
  useVerClinica,
} from "@/lib/api/generado";
import { usarArchivo } from "@/lib/api/archivos";
import { descargar } from "@/lib/api/pedir";
import { fecha } from "@/lib/formato";
import { erroresDe } from "@/lib/formulario";
import { t } from "@/textos/es";

const s = t.soporte;
type Abierto = { tipo: "suspender" } | { tipo: "rechazar"; pago: string } | { tipo: "ver"; archivo: Blob } | null;

export default function PaginaClinica() {
  const { id } = useParams<{ id: string }>();
  const { data, error } = useVerClinica(id);
  return (
    <>
      <Boton asChild tipo="enlace">
        <Link href="/admin-plataforma">← {s.volver}</Link>
      </Boton>
      {error && <AvisoError>{error.message}</AvisoError>}
      {data ? <Detalle clinica={data} /> : !error && <p className="text-tenue">{t.cargando}</p>}
    </>
  );
}

function Detalle({ clinica: c }: { clinica: DetalleClinica }) {
  const consultas = useQueryClient();
  const [abierto, setAbierto] = useState<Abierto>(null);
  const cerrar = () => setAbierto(null);
  const accion = useMutation({
    mutationFn: (hacer: () => Promise<void>) => hacer(),
    onSuccess: async () => {
      // Cambia la ficha y también la lista.
      await consultas.invalidateQueries();
      cerrar();
    },
  });
  const ver = useMutation({
    mutationFn: (pago: string) => descargar(getComprobanteUrl(c.id, pago)),
    onSuccess: (archivo) => setAbierto({ tipo: "ver", archivo }),
  });
  const plan = c.suscripcion;
  const vence = plan.graciaHasta ?? plan.fin;
  const enPrueba = plan.estado === "EN_PRUEBA";
  const fallo = accion.error ?? ver.error;

  return (
    <>
      <div className="flex flex-wrap items-center gap-3">
        <h1 className="text-2xl font-semibold">{c.nombre}</h1>
        <Etiqueta tono={c.estado === "ACTIVA" ? "bien" : "mal"}>{s.estados[c.estado]}</Etiqueta>
      </div>
      {fallo && !abierto && <AvisoError>{erroresDe(fallo).dias ?? erroresDe(fallo).plan ?? fallo.message}</AvisoError>}
      {accion.isSuccess && <Aviso tono="exito">{t.guardado}</Aviso>}
      <Tarjeta titulo={s.datos}>
        {c.motivoSuspension && <AvisoError>{c.motivoSuspension}</AvisoError>}
        <p className="text-tenue break-words">
          {[c.ciudad, c.telefono, c.email, `${s.desde} ${fecha(c.creadoEn)}`].filter(Boolean).join(" · ")}
        </p>
        <p>
          <strong>{(t.planes as Record<string, string>)[plan.plan] ?? plan.plan}</strong> · {t.plan.estados[plan.estado]}
          {vence && ` · ${t.plan.hasta.toLowerCase()} ${fecha(vence)}`}
        </p>
        <p className="text-tenue text-sm">
          {t.plan.uso}: {c.uso.citasCreadas} {t.plan.citas} · {c.uso.whatsappEnviados} {t.plan.whatsapp}
        </p>
      </Tarjeta>
      <Tarjeta titulo={t.plan.pagos}>
        <ListaPagos
          pagos={c.pagos}
          acciones={(pago) => (
            <div className="flex flex-wrap gap-2">
              <Boton tipo="secundario" disabled={ver.isPending} onClick={() => ver.mutate(pago.id)}>
                {s.verComprobante}
              </Boton>
              {pago.estado === "PENDIENTE" && (
                <>
                  <Boton disabled={accion.isPending} onClick={() => accion.mutate(() => confirmarPago(c.id, pago.id))}>
                    {s.confirmar}
                  </Boton>
                  <Boton tipo="peligro" onClick={() => setAbierto({ tipo: "rechazar", pago: pago.id })}>
                    {s.rechazar}
                  </Boton>
                </>
              )}
            </div>
          )}
        />
      </Tarjeta>
      <Tarjeta titulo={s.acciones}>
        <form
          className="flex flex-wrap items-end gap-3"
          onSubmit={(e) => {
            e.preventDefault();
            const elegido = String(new FormData(e.currentTarget).get("plan"));
            accion.mutate(() => cambiarPlan(c.id, { plan: elegido }));
          }}
        >
          <Seleccion etiqueta={t.plan.plan} name="plan" key={plan.plan} defaultValue={plan.plan}>
            {Object.entries(t.planes).map(([codigo, nombre]) => (
              <option key={codigo} value={codigo}>
                {nombre}
              </option>
            ))}
          </Seleccion>
          <Boton type="submit" tipo="secundario" disabled={accion.isPending}>
            {s.cambiarPlan}
          </Boton>
        </form>
        {enPrueba && (
          <form
            className="flex flex-wrap items-end gap-3"
            onSubmit={(e) => {
              e.preventDefault();
              const dias = Number(new FormData(e.currentTarget).get("dias"));
              accion.mutate(() => extenderPrueba(c.id, { dias }));
            }}
          >
            <Campo etiqueta={s.dias} name="dias" type="number" min={1} max={90} defaultValue={15} />
            <Boton type="submit" tipo="secundario" disabled={accion.isPending}>
              {s.extender}
            </Boton>
          </form>
        )}
        {c.estado === "ACTIVA" ? (
          <Boton tipo="peligro" onClick={() => setAbierto({ tipo: "suspender" })}>
            {s.suspender}
          </Boton>
        ) : (
          <Boton disabled={accion.isPending} onClick={() => accion.mutate(() => reactivarClinica(c.id))}>
            {s.reactivar}
          </Boton>
        )}
      </Tarjeta>
      {abierto?.tipo === "ver" && <Comprobante archivo={abierto.archivo} cerrar={cerrar} />}
      {(abierto?.tipo === "suspender" || abierto?.tipo === "rechazar") && (
        <PedirMotivo
          titulo={abierto.tipo === "suspender" ? s.suspender : s.rechazar}
          etiqueta={abierto.tipo === "suspender" ? s.motivoSuspender : s.motivoRechazo}
          ocupado={accion.isPending}
          error={accion.error}
          cerrar={cerrar}
          enviar={(motivo) =>
            accion.mutate(() => (abierto.tipo === "suspender" ? suspenderClinica(c.id, { motivo }) : rechazarPago(c.id, abierto.pago, { motivo })))
          }
        />
      )}
    </>
  );
}

function PedirMotivo(p: {
  titulo: string;
  etiqueta: string;
  ocupado: boolean;
  error: Error | null;
  cerrar: () => void;
  enviar: (motivo: string) => void;
}) {
  const form = useForm({ defaultValues: { motivo: "" } });
  const delCampo = erroresDe(p.error).motivo;
  return (
    <Dialogo titulo={p.titulo} alCerrar={p.cerrar}>
      <form noValidate className="space-y-4" onSubmit={form.handleSubmit((d) => p.enviar(d.motivo))}>
        <Campo etiqueta={p.etiqueta} error={delCampo} {...form.register("motivo")} />
        {p.error && !delCampo && <AvisoError>{p.error.message}</AvisoError>}
        <div className="flex flex-wrap justify-end gap-3">
          <Boton type="button" tipo="secundario" onClick={p.cerrar}>
            {t.cancelar}
          </Boton>
          <Boton type="submit" disabled={p.ocupado}>
            {p.titulo}
          </Boton>
        </div>
      </form>
    </Dialogo>
  );
}

function Comprobante({ archivo, cerrar }: { archivo: Blob; cerrar: () => void }) {
  return (
    <Dialogo titulo={t.plan.comprobante} alCerrar={cerrar}>
      {archivo.type === "application/pdf" ? (
        <EnlacePdf archivo={archivo} />
      ) : (
        <Imagen archivo={archivo} descripcion={t.plan.comprobante} className="max-h-[70dvh] w-full object-contain" />
      )}
      <Boton tipo="secundario" ancho="completo" onClick={cerrar}>
        {t.cerrar}
      </Boton>
    </Dialogo>
  );
}

function EnlacePdf({ archivo }: { archivo: Blob }) {
  const enlazar = useCallback((a: HTMLAnchorElement) => usarArchivo(archivo, (url) => (a.href = url)), [archivo]);
  return (
    <Boton asChild ancho="completo">
      <a ref={enlazar} target="_blank" rel="noreferrer">
        {s.abrirPdf}
      </a>
    </Boton>
  );
}
