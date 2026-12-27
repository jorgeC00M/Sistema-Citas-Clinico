"use client";

import { zodResolver } from "@hookform/resolvers/zod";
import { useQuery } from "@tanstack/react-query";
import { useForm } from "react-hook-form";
import { z } from "zod";
import { AvisoError } from "@/components/ui/aviso";
import { Boton } from "@/components/ui/boton";
import { Campo } from "@/components/ui/campo";
import { Mensaje } from "@/components/ui/mensaje";
import { type Detalle, useAceptarInvitacion, verInvitacion } from "@/lib/api/generado";
import { useCodigoDeEnlace } from "@/lib/enlace";
import { campos, erroresDe } from "@/lib/formulario";
import { useEntrar } from "@/lib/usar-sesion";
import { t } from "@/textos/es";

export function AceptarInvitacion() {
  const token = useCodigoDeEnlace();
  const consulta = useQuery({
    queryKey: ["invitacion", token],
    queryFn: () => verInvitacion({ token: token! }),
    enabled: !!token,
    staleTime: Infinity,
  });

  if (token === "") {
    return <Mensaje titulo={t.restablecer.sinEnlaceTitulo} texto={t.invitacion.sinEnlace} enlace="/ingresar" boton={t.ingresar.boton} />;
  }
  if (consulta.error) {
    return <Mensaje titulo={consulta.error.message} texto={t.invitacion.sinEnlace} enlace="/ingresar" boton={t.ingresar.boton} />;
  }
  if (!token || !consulta.data) return <p className="text-tenue">{t.cargando}</p>;
  return (
    <>
      <div className="space-y-2">
        <h1 className="text-2xl font-semibold">
          {t.invitacion.titulo} {consulta.data.clinica}
        </h1>
        <p className="text-tenue">
          {t.invitacion.como}: {consulta.data.roles.map((r) => t.roles[r]).join(" y ")}
        </p>
        <p className="font-medium break-all">{consulta.data.email}</p>
      </div>
      {consulta.data.tieneCuenta ? <ConCuenta token={token} /> : <CuentaNueva token={token} invitacion={consulta.data} />}
    </>
  );
}

function ConCuenta({ token }: { token: string }) {
  const aceptar = useAceptarInvitacion();
  if (aceptar.isSuccess) {
    return <Mensaje titulo={t.invitacion.listoTitulo} texto={t.invitacion.listo} enlace="/ingresar" boton={t.ingresar.boton} />;
  }
  return (
    <div className="space-y-4">
      <p>{t.invitacion.tieneCuenta}</p>
      {aceptar.error && <AvisoError>{aceptar.error.message}</AvisoError>}
      <Boton
        ancho="completo"
        disabled={aceptar.isPending}
        onClick={() => aceptar.mutate({ data: { token, nombre: null, apellido: null, password: null } })}
      >
        {t.invitacion.boton}
      </Boton>
    </div>
  );
}

const datos = z.object({
  nombre: z.string().trim().min(1, t.registro.falta),
  apellido: z.string().trim().min(1, t.registro.falta),
  password: z.string().min(10, t.restablecer.corta),
});

function CuentaNueva({ token, invitacion }: { token: string; invitacion: Detalle }) {
  const form = useForm({ resolver: zodResolver(datos) });
  const entrar = useEntrar("/panel");
  const aceptar = useAceptarInvitacion({
    mutation: { onSuccess: (_, { data }) => entrar.mutate({ data: { email: invitacion.email, password: data.password! } }) },
  });
  const campo = campos(form, aceptar.error);
  const error = entrar.error ?? aceptar.error;
  return (
    <form noValidate className="space-y-4" onSubmit={form.handleSubmit((d) => aceptar.mutate({ data: { token, ...d } }))}>
      <p>{t.invitacion.crear}</p>
      <Campo etiqueta={t.registro.nombre} autoComplete="given-name" {...campo("nombre")} />
      <Campo etiqueta={t.registro.apellido} autoComplete="family-name" {...campo("apellido")} />
      {/* Para que el gestor de contraseñas guarde también el correo. */}
      <input type="email" autoComplete="username" value={invitacion.email} readOnly hidden />
      <Campo etiqueta={t.ingresar.password} type="password" autoComplete="new-password" ayuda={t.registro.ayudaPassword} {...campo("password")} />
      {error && Object.keys(erroresDe(error)).length === 0 && <AvisoError>{error.message}</AvisoError>}
      <Boton type="submit" ancho="completo" disabled={aceptar.isPending || aceptar.isSuccess}>
        {t.invitacion.boton}
      </Boton>
    </form>
  );
}
