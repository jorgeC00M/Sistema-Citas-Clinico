"use client";

import { zodResolver } from "@hookform/resolvers/zod";
import Link from "next/link";
import { useForm } from "react-hook-form";
import { z } from "zod";
import { AvisoError } from "@/components/ui/aviso";
import { Boton } from "@/components/ui/boton";
import { Campo } from "@/components/ui/campo";
import { useRecuperar } from "@/lib/api/generado";
import { t } from "@/textos/es";

const datos = z.object({ email: z.string().trim().pipe(z.email(t.recuperar.emailInvalido)) });

export function FormularioRecuperar() {
  const { register, handleSubmit, formState } = useForm({ resolver: zodResolver(datos) });
  const pedido = useRecuperar();

  if (pedido.isSuccess) {
    return (
      <div role="status" className="space-y-3">
        <h1 className="text-2xl font-semibold">{t.recuperar.listoTitulo}</h1>
        <p className="text-tenue">{t.recuperar.listo}</p>
        <Volver />
      </div>
    );
  }
  return (
    <>
      <div className="space-y-2">
        <h1 className="text-2xl font-semibold">{t.recuperar.titulo}</h1>
        <p className="text-tenue">{t.recuperar.ayuda}</p>
      </div>
      <form noValidate className="space-y-4" onSubmit={handleSubmit((d) => pedido.mutate({ data: d }))}>
        {pedido.error && <AvisoError>{pedido.error.message}</AvisoError>}
        <Campo
          etiqueta={t.ingresar.email}
          type="email"
          autoComplete="username"
          error={formState.errors.email?.message}
          {...register("email")}
        />
        <Boton type="submit" ancho="completo" disabled={pedido.isPending}>
          {pedido.isPending ? t.recuperar.enviando : t.recuperar.boton}
        </Boton>
      </form>
      <Volver />
    </>
  );
}

function Volver() {
  return (
    <Boton asChild tipo="enlace">
      <Link href="/ingresar">{t.recuperar.volver}</Link>
    </Boton>
  );
}
