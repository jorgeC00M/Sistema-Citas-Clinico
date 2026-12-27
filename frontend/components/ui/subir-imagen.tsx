"use client";

import { useQuery } from "@tanstack/react-query";
import { useCallback, useState } from "react";
import { AvisoError } from "@/components/ui/aviso";
import { Boton } from "@/components/ui/boton";
import { MAXIMO_BYTES, usarArchivo } from "@/lib/api/archivos";
import { descargar } from "@/lib/api/pedir";
import { erroresDe } from "@/lib/formulario";
import { t } from "@/textos/es";

type Accion = { isPending: boolean; error: Error | null };
type Props = {
  url: string;
  hay: boolean;
  descripcion: string;
  textos: { subir: string; cambiar: string };
  cambiar: Accion & { mutate: (archivo: File) => void };
  quitar: Accion & { mutate: () => void };
  className?: string;
};

/** Cambia una imagen guardada en el servidor. */
export function SubirImagen({ url, hay, descripcion, textos, cambiar, quitar, className }: Props) {
  const [muyGrande, setMuyGrande] = useState(false);
  const error = cambiar.error ?? quitar.error;
  const mensaje = muyGrande ? t.miClinica.muyGrande : (erroresDe(error).archivo ?? error?.message);
  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center gap-4">
        {hay && <ImagenRemota url={url} descripcion={descripcion} className={className} />}
        <div className="flex flex-wrap gap-3">
          <label className="border-borde hover:bg-fondo has-focus-visible:outline-marca inline-flex min-h-11 cursor-pointer items-center rounded-lg border px-4 font-medium has-focus-visible:outline-2">
            {hay ? textos.cambiar : textos.subir}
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
                if (archivo.size <= MAXIMO_BYTES) cambiar.mutate(archivo);
              }}
            />
          </label>
          {hay && (
            <Boton type="button" tipo="secundario" disabled={quitar.isPending} onClick={() => quitar.mutate()}>
              {t.quitar}
            </Boton>
          )}
        </div>
      </div>
      <p className="text-tenue text-sm">{t.miClinica.ayudaLogo}</p>
      {mensaje && <AvisoError>{mensaje}</AvisoError>}
    </div>
  );
}

export function ImagenRemota({ url, descripcion, className }: { url: string; descripcion: string; className?: string }) {
  const { data } = useQuery({ queryKey: ["imagen", url], queryFn: () => descargar(url) });
  return data ? <Imagen archivo={data} descripcion={descripcion} className={className} /> : null;
}

/** Imagen que llega por la API: necesita la sesión, así que no puede cargarse con una dirección normal. */
export function Imagen({ archivo, descripcion, className }: { archivo: Blob; descripcion: string; className?: string }) {
  const mostrar = useCallback((img: HTMLImageElement) => usarArchivo(archivo, (url) => (img.src = url)), [archivo]);
  // eslint-disable-next-line @next/next/no-img-element
  return <img ref={mostrar} alt={descripcion} className={className} />;
}
