"use client";

import { zodResolver } from "@hookform/resolvers/zod";
import { useQueryClient } from "@tanstack/react-query";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { useForm } from "react-hook-form";
import { z } from "zod";
import { AvisoError } from "@/components/ui/aviso";
import { Boton } from "@/components/ui/boton";
import { Campo } from "@/components/ui/campo";
import { useLogin } from "@/lib/api/generado";
import { guardarToken, recordarClinica } from "@/lib/sesion";
import { t } from "@/textos/es";

const datos = z.object({
  email: z.string().trim().min(1, t.ingresar.faltaEmail),
  password: z.string().min(1, t.ingresar.faltaPassword),
});

export function FormularioIngresar() {
  const router = useRouter();
  const consultas = useQueryClient();
  const { register, handleSubmit, formState } = useForm({ resolver: zodResolver(datos) });
  const login = useLogin({
    mutation: {
      onSuccess: (acceso) => {
        consultas.clear();
        recordarClinica(null);
        guardarToken(acceso.token);
        router.replace("/panel");
      },
    },
  });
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
      <Boton asChild tipo="enlace">
        <Link href="/recuperar">{t.ingresar.olvide}</Link>
      </Boton>
    </>
  );
}
