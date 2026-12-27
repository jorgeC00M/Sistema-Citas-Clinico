"use client";

import { zodResolver } from "@hookform/resolvers/zod";
import Link from "next/link";
import { useForm } from "react-hook-form";
import { z } from "zod";
import { AvisoError } from "@/components/ui/aviso";
import { Boton } from "@/components/ui/boton";
import { Campo } from "@/components/ui/campo";
import { useEntrar } from "@/lib/usar-sesion";
import { t } from "@/textos/es";

const datos = z.object({
  email: z.string().trim().min(1, t.ingresar.faltaEmail),
  password: z.string().min(1, t.ingresar.faltaPassword),
});

export function FormularioIngresar() {
  const { register, handleSubmit, formState } = useForm({ resolver: zodResolver(datos) });
  const login = useEntrar("/panel");
  const ocupado = login.isPending || login.isSuccess;

  return (
    <>
      <h1 className="text-2xl font-semibold">{t.ingresar.titulo}</h1>
      <form noValidate className="space-y-4" onSubmit={handleSubmit((d) => login.mutate({ data: d }))}>
        {login.error && <AvisoError>{login.error.message}</AvisoError>}
        <Campo
          etiqueta={t.ingresar.email}
          type="email"
          autoComplete="username"
          error={formState.errors.email?.message}
          {...register("email")}
        />
        <Campo
          etiqueta={t.ingresar.password}
          type="password"
          autoComplete="current-password"
          error={formState.errors.password?.message}
          {...register("password")}
        />
        <Boton type="submit" ancho="completo" disabled={ocupado}>
          {ocupado ? t.ingresar.enviando : t.ingresar.boton}
        </Boton>
      </form>
      <div className="flex flex-wrap justify-between gap-x-4">
        <Boton asChild tipo="enlace">
          <Link href="/recuperar">{t.ingresar.olvide}</Link>
        </Boton>
        <Boton asChild tipo="enlace">
          <Link href="/registro">{t.ingresar.crear}</Link>
        </Boton>
      </div>
    </>
  );
}
