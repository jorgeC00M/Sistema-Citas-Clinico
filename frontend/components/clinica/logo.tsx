"use client";

import { useQuery, useQueryClient } from "@tanstack/react-query";
import { useCallback, useState } from "react";
import { AvisoError } from "@/components/ui/aviso";
import { Boton } from "@/components/ui/boton";
import { Tarjeta } from "@/components/ui/tarjeta";
import { getDatosQueryKey, getLogoUrl, useCambiarLogo, useDatos, useQuitarLogo } from "@/lib/api/generado";
import { MAXIMO_BYTES, usarArchivo } from "@/lib/api/archivos";
import { descargar } from "@/lib/api/pedir";
import { erroresDe } from "@/lib/formulario";
import { t } from "@/textos/es";

const CLAVE = ["logo"];

export function LogoClinica() {
  const consultas = useQueryClient();
  const { data: clinica } = useDatos();
  const imagen = useQuery({ queryKey: CLAVE, queryFn: () => descargar(getLogoUrl()), enabled: !!clinica?.tieneLogo });
  const [muyGrande, setMuyGrande] = useState(false);
  const alTerminar = {
    mutation: {
      onSuccess: async () => {
        consultas.removeQueries({ queryKey: CLAVE });
        await consultas.invalidateQueries({ queryKey: getDatosQueryKey() });
      },
    },
  };
  const cambiar = useCambiarLogo(alTerminar);
  const quitar = useQuitarLogo(alTerminar);
  const error = cambiar.error ?? quitar.error;
  const mensaje = muyGrande ? t.miClinica.muyGrande : (erroresDe(error).archivo ?? error?.message);

  return (
    <Tarjeta titulo={t.miClinica.logo}>
      <div className="flex flex-wrap items-center gap-4">
        {clinica?.tieneLogo && imagen.data && <Imagen archivo={imagen.data} descripcion={t.miClinica.logoDe} className="size-20 object-contain" />}
        <div className="flex flex-wrap gap-3">
          <label className="border-borde hover:bg-fondo has-focus-visible:outline-marca inline-flex min-h-11 cursor-pointer items-center rounded-lg border px-4 font-medium has-focus-visible:outline-2">
            {clinica?.tieneLogo ? t.miClinica.cambiarLogo : t.miClinica.subirLogo}
            <input
              type="file"
              accept="image/png,image/jpeg,image/webp"
              className="sr-only"
              disabled={cambiar.isPending}
              onChange={(e) => {
                const archivo = e.target.files?.[0];
                e.target.value = "";
                if (!archivo) return;
                setMuyGrande(archivo.size > MAXIMO_BYTES);
                if (archivo.size <= MAXIMO_BYTES) cambiar.mutate({ data: { archivo } });
              }}
            />
          </label>
          {clinica?.tieneLogo && (
            <Boton tipo="secundario" disabled={quitar.isPending} onClick={() => quitar.mutate()}>
              {t.miClinica.quitarLogo}
            </Boton>
          )}
        </div>
      </div>
      <p className="text-tenue text-sm">{t.miClinica.ayudaLogo}</p>
      {mensaje && <AvisoError>{mensaje}</AvisoError>}
    </Tarjeta>
  );
}

/** Imagen que llega por la API: necesita la sesión, así que no puede cargarse con una dirección normal. */
export function Imagen({ archivo, descripcion, className }: { archivo: Blob; descripcion: string; className?: string }) {
  const mostrar = useCallback((img: HTMLImageElement) => usarArchivo(archivo, (url) => (img.src = url)), [archivo]);
  // eslint-disable-next-line @next/next/no-img-element
  return <img ref={mostrar} alt={descripcion} className={className} />;
}
