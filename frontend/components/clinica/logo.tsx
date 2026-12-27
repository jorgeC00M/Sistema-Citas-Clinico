"use client";

import { SubirImagen } from "@/components/ui/subir-imagen";
import { Tarjeta } from "@/components/ui/tarjeta";
import { useAlGuardar } from "@/lib/al-guardar";
import { getLogoUrl, useCambiarLogo, useDatos, useQuitarLogo } from "@/lib/api/generado";
import { t } from "@/textos/es";

export function LogoClinica() {
  const { data: clinica } = useDatos();
  const alGuardar = useAlGuardar();
  const cambiar = useCambiarLogo(alGuardar);
  const quitar = useQuitarLogo(alGuardar);
  return (
    <Tarjeta titulo={t.miClinica.logo}>
      <SubirImagen
        url={getLogoUrl()}
        hay={!!clinica?.tieneLogo}
        descripcion={t.miClinica.logoDe}
        textos={{ subir: t.miClinica.subirLogo, cambiar: t.miClinica.cambiarLogo }}
        cambiar={{ ...cambiar, mutate: (archivo) => cambiar.mutate({ data: { archivo } }) }}
        quitar={{ ...quitar, mutate: () => quitar.mutate() }}
        className="size-20 object-contain"
      />
    </Tarjeta>
  );
}
