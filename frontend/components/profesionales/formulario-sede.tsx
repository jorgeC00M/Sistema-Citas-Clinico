"use client";

import { MapPin } from "lucide-react";
import { useState } from "react";
import { useForm } from "react-hook-form";
import { Mapa, type Punto } from "@/components/profesionales/mapa";
import { Boton } from "@/components/ui/boton";
import { Area, Campo, Seleccion } from "@/components/ui/campo";
import { Pie } from "@/components/ui/pie";
import { useAlGuardar } from "@/lib/al-guardar";
import { type EdicionSede, EdicionSedeDepartamento, type SedeVista, useCambiarSede, useCrearSede } from "@/lib/api/generado";
import { campos } from "@/lib/formulario";
import { t } from "@/textos/es";

const s = t.sedes;
const CAPITALES: Record<string, Punto> = {
  CHUQUISACA: { lat: -19.0476, lng: -65.2595 },
  LA_PAZ: { lat: -16.4957, lng: -68.1335 },
  COCHABAMBA: { lat: -17.3935, lng: -66.157 },
  ORURO: { lat: -17.9698, lng: -67.1148 },
  POTOSI: { lat: -19.5892, lng: -65.7533 },
  TARIJA: { lat: -21.5339, lng: -64.7341 },
  SANTA_CRUZ: { lat: -17.7833, lng: -63.1821 },
  BENI: { lat: -14.8333, lng: -64.9 },
  PANDO: { lat: -11.0267, lng: -68.7692 },
};

/** Crea una sede o cambia la indicada. */
export function FormularioSede({ sede, alGuardar, cerrar }: { sede?: SedeVista; alGuardar?: () => void; cerrar?: () => void }) {
  const form = useForm<EdicionSede>({
    defaultValues: {
      nombre: sede?.nombre ?? "",
      direccion: sede?.direccion ?? "",
      referencia: sede?.referencia ?? "",
      ciudad: sede?.ciudad ?? "",
      departamento: sede?.departamento ?? null,
      telefono: sede?.telefono ?? "",
      whatsapp: sede?.whatsapp ?? "",
      instruccionesLlegada: sede?.instruccionesLlegada ?? "",
      version: sede?.version ?? 1,
    },
  });
  const [punto, setPunto] = useState<Punto | null>(sede?.latitud != null && sede.longitud != null ? { lat: sede.latitud, lng: sede.longitud } : null);
  const [conMapa, setConMapa] = useState(false);
  const opciones = useAlGuardar(alGuardar);
  const crear = useCrearSede(opciones);
  const cambiar = useCambiarSede(opciones);
  const accion = sede ? cambiar : crear;
  const campo = campos(form, accion.error);
  const enviar = form.handleSubmit((d) => {
    const data = { ...d, departamento: d.departamento || null, latitud: punto?.lat ?? null, longitud: punto?.lng ?? null };
    if (sede) cambiar.mutate({ id: sede.id, data });
    else crear.mutate({ data });
  });

  return (
    <form noValidate className="space-y-4" onSubmit={enviar}>
      <div className="grid gap-4 sm:grid-cols-2">
        <Campo etiqueta={s.nombre} {...campo("nombre")} />
        <Campo etiqueta={s.direccion} {...campo("direccion")} />
        <Campo etiqueta={s.referencia} ayuda={s.ayudaReferencia} {...campo("referencia")} />
        <Campo etiqueta={t.registro.ciudad} {...campo("ciudad")} />
        <Seleccion etiqueta={s.departamento} ayuda={s.ayudaDepartamento} {...campo("departamento")}>
          <option value="">{t.elige}</option>
          {Object.values(EdicionSedeDepartamento).map((d) => (
            <option key={d} value={d}>
              {t.departamentos[d]}
            </option>
          ))}
        </Seleccion>
        <Campo etiqueta={s.telefono} type="tel" {...campo("telefono")} />
        <Campo etiqueta={s.whatsapp} type="tel" {...campo("whatsapp")} />
      </div>
      <Area etiqueta={s.instrucciones} ayuda={s.ayudaInstrucciones} {...campo("instruccionesLlegada")} />
      {conMapa ? (
        <Mapa punto={punto} centro={CAPITALES[form.getValues("departamento") || "COCHABAMBA"]!} alMarcar={setPunto} />
      ) : (
        <Boton type="button" tipo="secundario" onClick={() => setConMapa(true)}>
          <MapPin aria-hidden className="size-5" />
          {punto ? s.cambiarPunto : s.marcar}
        </Boton>
      )}
      {(conMapa || punto) && (
        <p role="status" className="text-tenue text-sm">
          {punto ? (
            <>
              {s.marcado}{" "}
              <a
                className="text-marca-fuerte underline"
                target="_blank"
                rel="noreferrer"
                href={`https://www.google.com/maps/search/?api=1&query=${punto.lat},${punto.lng}`}
              >
                {s.comprobar}
              </a>
            </>
          ) : (
            s.toca
          )}
        </p>
      )}
      <Pie error={accion.error} ocupado={accion.isPending} cerrar={cerrar} />
    </form>
  );
}
