"use client";

import { zodResolver } from "@hookform/resolvers/zod";
import Link from "next/link";
import { useForm } from "react-hook-form";
import { z } from "zod";
import { AvisoError } from "@/components/ui/aviso";
import { Boton } from "@/components/ui/boton";
import { Campo, Grupo, Opcion, Seleccion } from "@/components/ui/campo";
import { useEspecialidades, useRegistrar } from "@/lib/api/generado";
import { campos, erroresDe } from "@/lib/formulario";
import { useEntrar } from "@/lib/usar-sesion";
import { t } from "@/textos/es";

const texto = z.string().trim().min(1, t.registro.falta);
const datos = z.object({
  tipo: z.enum(["CONSULTORIO", "CLINICA"], t.elige),
  clinica: texto,
  especialidad: texto,
  ciudad: texto,
  nombre: texto,
  apellido: texto,
  telefono: texto,
  email: z.email(t.recuperar.emailInvalido),
  password: z.string().min(10, t.restablecer.corta),
});

export function FormularioRegistro() {
  const especialidades = useEspecialidades();
  const form = useForm({ resolver: zodResolver(datos), defaultValues: { tipo: "CONSULTORIO" } });
  const entrar = useEntrar("/panel/bienvenida");
  const registro = useRegistrar({
    mutation: { onSuccess: (_, { data }) => entrar.mutate({ data: { email: data.email, password: data.password } }) },
  });
  const campo = campos(form, registro.error);
  const ocupado = registro.isPending || registro.isSuccess;
  const error = entrar.error ?? especialidades.error ?? registro.error;

  return (
    <>
      <div>
        <h1 className="text-2xl font-semibold">{t.registro.titulo}</h1>
        <p className="text-tenue mt-1">{t.registro.ayuda}</p>
      </div>
      <form noValidate className="space-y-4" onSubmit={form.handleSubmit((d) => registro.mutate({ data: d }))}>
        <Grupo titulo={t.registro.tipo}>
          <Opcion type="radio" value="CONSULTORIO" etiqueta={t.registro.CONSULTORIO} ayuda={t.registro.ayudaConsultorio} {...form.register("tipo")} />
          <Opcion type="radio" value="CLINICA" etiqueta={t.registro.CLINICA} ayuda={t.registro.ayudaClinica} {...form.register("tipo")} />
        </Grupo>
        <Campo etiqueta={t.registro.clinica} autoComplete="organization" {...campo("clinica")} />
        <Seleccion etiqueta={t.registro.especialidad} {...campo("especialidad")}>
          <option value="">{t.elige}</option>
          {especialidades.data?.map((e) => (
            <option key={e.codigo} value={e.codigo}>
              {e.nombre}
            </option>
          ))}
        </Seleccion>
        <Campo etiqueta={t.registro.ciudad} autoComplete="address-level2" {...campo("ciudad")} />
        <Campo etiqueta={t.registro.nombre} autoComplete="given-name" {...campo("nombre")} />
        <Campo etiqueta={t.registro.apellido} autoComplete="family-name" {...campo("apellido")} />
        <Campo etiqueta={t.registro.telefono} type="tel" autoComplete="tel" {...campo("telefono")} />
        <Campo etiqueta={t.ingresar.email} type="email" autoComplete="username" {...campo("email")} />
        <Campo etiqueta={t.ingresar.password} type="password" autoComplete="new-password" ayuda={t.registro.ayudaPassword} {...campo("password")} />
        {error && Object.keys(erroresDe(error)).length === 0 && <AvisoError>{error.message}</AvisoError>}
        <Boton type="submit" ancho="completo" disabled={ocupado}>
          {ocupado ? t.registro.enviando : t.registro.boton}
        </Boton>
      </form>
      <Boton asChild tipo="enlace">
        <Link href="/ingresar">{t.registro.yaTengo}</Link>
      </Boton>
    </>
  );
}
