"use client";

import { zodResolver } from "@hookform/resolvers/zod";
import Link from "next/link";
import { useForm } from "react-hook-form";
import { z } from "zod";
import { AvisoError } from "@/components/ui/aviso";
import { Boton } from "@/components/ui/boton";
import { Campo } from "@/components/ui/campo";
import { Mensaje } from "@/components/ui/mensaje";
import { useRestablecer } from "@/lib/api/generado";
import { ErrorApi } from "@/lib/api/pedir";
import { useCodigoDeEnlace } from "@/lib/enlace";
import { t } from "@/textos/es";

const datos = z.object({ password: z.string().min(10, t.restablecer.corta) });

export function FormularioRestablecer() {
  const token = useCodigoDeEnlace();
  const { register, handleSubmit, formState } = useForm({ resolver: zodResolver(datos) });
  const cambio = useRestablecer();

  if (token === null) return <p className="text-tenue">{t.cargando}</p>;
  if (cambio.isSuccess) {
    return <Mensaje titulo={t.restablecer.listoTitulo} texto={t.restablecer.listo} enlace="/ingresar" boton={t.ingresar.boton} />;
  }
  if (!token) {
    return (
      <Mensaje
        titulo={t.restablecer.sinEnlaceTitulo}
        texto={t.restablecer.sinEnlace}
        enlace="/recuperar"
        boton={t.restablecer.pedirOtro}
      />
    );
  }

  const error = cambio.error;
  const errorCampo = error instanceof ErrorApi ? error.detalles.password : undefined;
  const vencido = error instanceof ErrorApi && error.codigo === "ENLACE_VENCIDO";
  return (
    <>
      <h1 className="text-2xl font-semibold">{t.restablecer.titulo}</h1>
      <form noValidate className="space-y-4" onSubmit={handleSubmit((d) => cambio.mutate({ data: { token, ...d } }))}>
        {error && !errorCampo && <AvisoError>{error.message}</AvisoError>}
        <Campo
          etiqueta={t.restablecer.password}
          type="password"
          autoComplete="new-password"
          ayuda={t.restablecer.ayuda}
          error={formState.errors.password?.message ?? errorCampo}
          {...register("password")}
        />
        <Boton type="submit" ancho="completo" disabled={cambio.isPending}>
          {cambio.isPending ? t.restablecer.enviando : t.restablecer.boton}
        </Boton>
      </form>
      {vencido && (
        <Boton asChild tipo="enlace">
          <Link href="/recuperar">{t.restablecer.pedirOtro}</Link>
        </Boton>
      )}
    </>
  );
}
