"use client";

import { useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import { useForm } from "react-hook-form";
import { DatosClinica, Guardado } from "@/components/clinica/datos";
import { LogoClinica } from "@/components/clinica/logo";
import { AvisoError } from "@/components/ui/aviso";
import { Boton } from "@/components/ui/boton";
import { Campo } from "@/components/ui/campo";
import { Tarjeta } from "@/components/ui/tarjeta";
import { getDatosQueryKey, useCambiarDireccionWeb, useDatos } from "@/lib/api/generado";
import { fecha } from "@/lib/formato";
import { campos, erroresDe } from "@/lib/formulario";
import { useClinicaActiva } from "@/lib/usar-sesion";
import { t } from "@/textos/es";

export default function PaginaClinica() {
  const [guardado, setGuardado] = useState(false);
  return (
    <>
      <DatosClinica alGuardar={() => setGuardado(true)} />
      <Guardado visible={guardado} />
      <LogoClinica />
      <DireccionWeb />
    </>
  );
}

function DireccionWeb() {
  const consultas = useQueryClient();
  const { zona } = useClinicaActiva();
  const { data } = useDatos();
  const form = useForm<{ slug: string }>({ values: { slug: data?.slug ?? "" } });
  const cambiar = useCambiarDireccionWeb({
    mutation: { onSuccess: (nuevos) => consultas.setQueryData(getDatosQueryKey(), nuevos) },
  });
  const error = cambiar.error;
  const espera = data?.slugEditableDesde;
  return (
    <Tarjeta titulo={t.miClinica.direccion}>
      <form noValidate className="space-y-4" onSubmit={form.handleSubmit((d) => cambiar.mutate({ data: d }))}>
        <Campo
          etiqueta={t.miClinica.direccion}
          readOnly={!!espera}
          autoCapitalize="none"
          spellCheck={false}
          ayuda={espera ? `${t.miClinica.direccionDesde} ${fecha(espera, zona)}.` : t.miClinica.ayudaDireccion}
          {...campos(form, error)("slug")}
        />
        {error && Object.keys(erroresDe(error)).length === 0 && <AvisoError>{error.message}</AvisoError>}
        <Guardado visible={cambiar.isSuccess} />
        {!espera && (
          <Boton type="submit" tipo="secundario" disabled={cambiar.isPending || !data}>
            {t.guardar}
          </Boton>
        )}
      </form>
    </Tarjeta>
  );
}
