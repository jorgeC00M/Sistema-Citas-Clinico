"use client";

import { useState } from "react";
import { useForm } from "react-hook-form";
import { AvisoError } from "@/components/ui/aviso";
import { Boton } from "@/components/ui/boton";
import { Campo, Grupo, Opcion, Seleccion } from "@/components/ui/campo";
import { Dialogo } from "@/components/ui/dialogo";
import { ErrorGeneral, Pie } from "@/components/ui/pie";
import { Etiqueta } from "@/components/ui/tarjeta";
import { useAlGuardar } from "@/lib/al-guardar";
import { type ExcepcionVista, useAgregarCierre, useAgregarExcepcion, useCierres, useExcepciones, useQuitarCierre, useQuitarExcepcion, useSedes } from "@/lib/api/generado";
import { fecha, fechaHora } from "@/lib/formato";
import { campos } from "@/lib/formulario";
import { hoyEn, sumarDias } from "@/lib/horario";
import { useClinicaActiva } from "@/lib/usar-sesion";
import { t } from "@/textos/es";

const a = t.ausencias;

/** Vacaciones, permisos y horas extra de un profesional (PRO-16). */
export function Ausencias({ id }: { id: string }) {
  const { data, error } = useExcepciones(id);
  const [abierto, setAbierto] = useState(false);
  const quitar = useQuitarExcepcion(useAlGuardar());
  const agregar = useAgregarExcepcion(useAlGuardar(() => setAbierto(false)));
  return (
    <Contenido {...{ data, error }} quitar={{ ...quitar, mutate: (excepcionId) => quitar.mutate({ id, excepcionId }) }} vacio={a.vacio}>
      <Boton
        onClick={() => {
          agregar.reset();
          setAbierto(true);
        }}
      >
        {a.agregar}
      </Boton>
      {abierto && (
        <Dialogo titulo={a.agregar} alCerrar={() => setAbierto(false)}>
          <Formulario conExtra error={agregar.error} ocupado={agregar.isPending} cerrar={() => setAbierto(false)} enviar={(d) => agregar.mutate({ id, data: d })} />
        </Dialogo>
      )}
    </Contenido>
  );
}

/** Días en que no atiende nadie, en toda la clínica o en una sede. */
export function Cierres() {
  const { data, error } = useCierres();
  const [abierto, setAbierto] = useState(false);
  const quitar = useQuitarCierre(useAlGuardar());
  const agregar = useAgregarCierre(useAlGuardar(() => setAbierto(false)));
  return (
    <Contenido {...{ data, error }} quitar={{ ...quitar, mutate: (id) => quitar.mutate({ id }) }} vacio={a.sinCierres} deTodos>
      <Boton
        onClick={() => {
          agregar.reset();
          setAbierto(true);
        }}
      >
        {a.agregarCierre}
      </Boton>
      {abierto && (
        <Dialogo titulo={a.agregarCierre} alCerrar={() => setAbierto(false)}>
          <Formulario
            error={agregar.error}
            ocupado={agregar.isPending}
            cerrar={() => setAbierto(false)}
            enviar={({ inicio, fin, sedeId, motivo }) => agregar.mutate({ data: { inicio, fin, sedeId, motivo } })}
          />
        </Dialogo>
      )}
    </Contenido>
  );
}

type PropsContenido = {
  data?: ExcepcionVista[];
  error: Error | null;
  quitar: { mutate: (id: string) => void; isPending: boolean; error: Error | null };
  vacio: string;
  deTodos?: boolean;
  children: React.ReactNode;
};

function Contenido({ data, error, quitar, vacio, deTodos, children }: PropsContenido) {
  const { zona } = useClinicaActiva();
  const sedes = useSedes();
  if (error) return <AvisoError>{error.message}</AvisoError>;
  if (!data) return <p className="text-tenue">{t.cargando}</p>;
  return (
    <div className="space-y-4">
      {data.length === 0 && <p className="text-tenue">{vacio}</p>}
      <ul className="divide-borde divide-y">
        {data.map((e) => (
          <li key={e.id} className="flex flex-wrap items-center gap-x-4 gap-y-2 py-3">
            <div className="min-w-0 flex-1 basis-56">
              <p className="font-medium">{periodo(e, zona)}</p>
              <p className="text-tenue text-sm break-words">
                {[e.motivo, sedes.data?.find((s) => s.id === e.sedeId)?.nombre].filter(Boolean).join(" · ")}
              </p>
              <Etiqueta tono={e.tipo === "BLOQUEO" ? "alerta" : "bien"}>{e.deTodos && !deTodos ? a.cierraTodo : a[e.tipo]}</Etiqueta>
            </div>
            {(deTodos || !e.deTodos) && (
              <Boton tipo="peligro" aria-label={`${t.quitar}: ${periodo(e, zona)}`} disabled={quitar.isPending} onClick={() => quitar.mutate(e.id)}>
                {t.quitar}
              </Boton>
            )}
          </li>
        ))}
      </ul>
      <ErrorGeneral error={quitar.error} />
      {children}
    </div>
  );
}

/** Días completos sin horas; lo demás, con horas. */
function periodo(e: ExcepcionVista, zona?: string) {
  const inicio = fechaHora(e.inicio, zona);
  const fin = fechaHora(e.fin, zona);
  if (inicio.endsWith("00:00") && fin.endsWith("00:00")) {
    const primero = fecha(e.inicio, zona);
    const ultimo = fecha(new Date(new Date(e.fin).getTime() - 60_000).toISOString(), zona);
    return primero === ultimo ? primero : `${primero} – ${ultimo}`;
  }
  return inicio.slice(0, 10) === fin.slice(0, 10) ? `${inicio}–${fin.slice(11)}` : `${inicio} – ${fin}`;
}

type Envio = { tipo: "BLOQUEO" | "HORARIO_EXTRA"; inicio: string; fin: string; sedeId: string | null; motivo: string };
type PropsFormulario = { conExtra?: boolean; error: Error | null; ocupado: boolean; cerrar: () => void; enviar: (d: Envio) => void };

function Formulario({ conExtra, error, ocupado, cerrar, enviar }: PropsFormulario) {
  const { zona } = useClinicaActiva();
  const sedes = useSedes().data?.filter((s) => s.activa) ?? [];
  const hoy = hoyEn(zona);
  const [tipo, setTipo] = useState<Envio["tipo"]>("BLOQUEO");
  const [porHoras, setPorHoras] = useState(false);
  const form = useForm({ defaultValues: { dia: hoy, hasta: hoy, desdeHora: "09:00", hastaHora: "13:00", sedeId: "", motivo: "" } });
  const campo = campos(form, error);
  const extra = tipo === "HORARIO_EXTRA";
  const conHoras = extra || porHoras;
  const deInicio = campo("inicio" as "dia").error;
  const deFin = campo("fin" as "dia").error;
  return (
    <form
      noValidate
      className="space-y-4"
      onSubmit={form.handleSubmit((d) => {
        if (!d.dia || (!conHoras && !d.hasta)) return form.setError(d.dia ? "hasta" : "dia", { message: a.faltaFecha });
        if (conHoras && (!d.desdeHora || !d.hastaHora)) return form.setError(d.desdeHora ? "hastaHora" : "desdeHora", { message: a.faltaHora });
        enviar({
          tipo,
          inicio: conHoras ? `${d.dia}T${d.desdeHora}` : `${d.dia}T00:00`,
          fin: conHoras ? `${d.dia}T${d.hastaHora}` : `${sumarDias(d.hasta, 1)}T00:00`,
          sedeId: d.sedeId || (extra && sedes.length === 1 ? sedes[0]!.id : null),
          motivo: d.motivo,
        });
      })}
    >
      {conExtra && (
        <Grupo titulo={a.que}>
          {(["BLOQUEO", "HORARIO_EXTRA"] as const).map((v) => (
            <Opcion key={v} type="radio" name="tipo" etiqueta={a[v]} ayuda={a.ayuda[v]} checked={tipo === v} onChange={() => setTipo(v)} />
          ))}
        </Grupo>
      )}
      {!extra && <Opcion etiqueta={a.soloHoras} checked={porHoras} onChange={(e) => setPorHoras(e.target.checked)} />}
      <div className="grid items-start gap-4 sm:grid-cols-2">
        <Campo etiqueta={conHoras ? a.dia : a.desde} type="date" min={hoy} {...campo("dia")} error={campo("dia").error ?? deInicio} />
        {!conHoras && <Campo etiqueta={a.hasta} type="date" min={hoy} {...campo("hasta")} error={campo("hasta").error ?? deFin} />}
      </div>
      {conHoras && (
        <div className="grid grid-cols-2 items-start gap-4">
          <Campo etiqueta={a.desdeHora} type="time" {...campo("desdeHora")} />
          <Campo etiqueta={a.hastaHora} type="time" {...campo("hastaHora")} error={campo("hastaHora").error ?? deFin} />
        </div>
      )}
      {sedes.length > 1 && (
        <Seleccion etiqueta={a.sede} {...campo("sedeId")}>
          <option value="">{extra ? t.elige : a.todasLasSedes}</option>
          {sedes.map((s) => (
            <option key={s.id} value={s.id}>
              {s.nombre}
            </option>
          ))}
        </Seleccion>
      )}
      <Campo etiqueta={a.motivo} ayuda={a.ayudaMotivo} maxLength={100} {...campo("motivo")} />
      <Pie error={error} ocupado={ocupado} cerrar={cerrar} />
    </form>
  );
}
