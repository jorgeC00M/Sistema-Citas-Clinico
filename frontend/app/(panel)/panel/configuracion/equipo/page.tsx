"use client";

import { useState } from "react";
import { useForm, useWatch } from "react-hook-form";
import { Aviso, AvisoError } from "@/components/ui/aviso";
import { Boton } from "@/components/ui/boton";
import { Campo, Grupo, Opcion, Seleccion } from "@/components/ui/campo";
import { Dialogo } from "@/components/ui/dialogo";
import { Pie } from "@/components/ui/pie";
import { Etiqueta, Tarjeta } from "@/components/ui/tarjeta";
import {
  type InvitacionNueva,
  type InvitacionVista,
  type MiembroVista,
  useAnularInvitacion,
  useCambiarRoles,
  useInvitar,
  useProfesionales,
  useReactivarMiembro,
  useReenviarInvitacion,
  useSuspenderMiembro,
  useVerEquipo,
} from "@/lib/api/generado";
import { useAlGuardar } from "@/lib/al-guardar";
import { fecha } from "@/lib/formato";
import { campos, erroresDe } from "@/lib/formulario";
import { useClinicaActiva } from "@/lib/usar-sesion";
import { t } from "@/textos/es";

const e = t.equipo;
const ROLES = ["ADMIN", "PROFESIONAL", "RECEPCION"] as const;
type Abierto = { tipo: "invitar" } | { tipo: "roles" | "suspender"; miembro: MiembroVista } | null;

export default function PaginaEquipo() {
  const { data, error } = useVerEquipo();
  const [abierto, setAbierto] = useState<Abierto>(null);
  const [enviada, setEnviada] = useState(false);
  const reactivar = useReactivarMiembro(useAlGuardar());
  const cerrar = () => setAbierto(null);
  if (error) return <AvisoError>{error.message}</AvisoError>;
  if (!data) return <p className="text-tenue">{t.cargando}</p>;

  return (
    <>
      {enviada && <Aviso tono="exito">{e.enviada}</Aviso>}
      <Tarjeta titulo={e.personas}>
        {reactivar.error && <AvisoError>{reactivar.error.message}</AvisoError>}
        <ul className="divide-borde divide-y">
          {data.miembros.map((m) => (
            <li key={m.id} className="flex flex-wrap items-center gap-x-4 gap-y-2 py-3">
              <div className="min-w-0 flex-1 basis-56">
                <p className="font-medium">
                  {m.nombre} {m.soyYo && <span className="text-tenue font-normal">({e.tu})</span>}
                </p>
                <p className="text-tenue text-sm break-all">{m.email}</p>
                <p className="text-sm">
                  {m.roles.map((r) => t.roles[r]).join(" y ")} {m.estado === "SUSPENDIDO" && <Etiqueta tono="mal">{e.SUSPENDIDO}</Etiqueta>}
                </p>
              </div>
              <div className="flex flex-wrap gap-2">
                <Boton tipo="secundario" onClick={() => setAbierto({ tipo: "roles", miembro: m })}>
                  {e.cambiarRoles}
                </Boton>
                {m.estado === "SUSPENDIDO" ? (
                  <Boton tipo="secundario" disabled={reactivar.isPending} onClick={() => reactivar.mutate({ id: m.id })}>
                    {e.reactivar}
                  </Boton>
                ) : (
                  !m.soyYo && (
                    <Boton tipo="peligro" onClick={() => setAbierto({ tipo: "suspender", miembro: m })}>
                      {e.suspender}
                    </Boton>
                  )
                )}
              </div>
            </li>
          ))}
        </ul>
        <Boton onClick={() => setAbierto({ tipo: "invitar" })}>{e.invitar}</Boton>
      </Tarjeta>
      {data.invitaciones.length > 0 && <Pendientes invitaciones={data.invitaciones} />}
      {abierto?.tipo === "invitar" && (
        <Invitar
          cerrar={cerrar}
          alInvitar={() => {
            setEnviada(true);
            cerrar();
          }}
        />
      )}
      {abierto?.tipo === "roles" && <CambiarRoles miembro={abierto.miembro} cerrar={cerrar} />}
      {abierto?.tipo === "suspender" && <Suspender miembro={abierto.miembro} cerrar={cerrar} />}
    </>
  );
}

function Pendientes({ invitaciones }: { invitaciones: InvitacionVista[] }) {
  const { zona } = useClinicaActiva();
  const reenviar = useReenviarInvitacion(useAlGuardar());
  const anular = useAnularInvitacion(useAlGuardar());
  const error = reenviar.error ?? anular.error;
  const ocupado = reenviar.isPending || anular.isPending;
  return (
    <Tarjeta titulo={e.pendientes}>
      {error && <AvisoError>{error.message}</AvisoError>}
      {reenviar.isSuccess && <Aviso tono="exito">{e.enviada}</Aviso>}
      <ul className="divide-borde divide-y">
        {invitaciones.map((i) => (
          <li key={i.id} className="flex flex-wrap items-center gap-x-4 gap-y-2 py-3">
            <div className="min-w-0 flex-1 basis-56">
              <p className="font-medium break-all">{i.email}</p>
              <p className="text-tenue text-sm">
                {i.roles.map((r) => t.roles[r]).join(" y ")} · {i.vencida ? e.vencida : `${e.vence} ${fecha(i.expiraEn, zona)}`}
              </p>
            </div>
            <div className="flex flex-wrap gap-2">
              <Boton tipo="secundario" disabled={ocupado} onClick={() => reenviar.mutate({ id: i.id })}>
                {e.reenviar}
              </Boton>
              <Boton tipo="peligro" disabled={ocupado} onClick={() => anular.mutate({ id: i.id })}>
                {e.anular}
              </Boton>
            </div>
          </li>
        ))}
      </ul>
    </Tarjeta>
  );
}

function Invitar({ cerrar, alInvitar }: { cerrar: () => void; alInvitar: () => void }) {
  const form = useForm<InvitacionNueva>({ defaultValues: { email: "", roles: [], profesionalId: "", nombreProfesional: "" } });
  const libres = useProfesionales().data?.profesionales.filter((p) => !p.tieneUsuario && p.activo) ?? [];
  const [roles, profesionalId] = useWatch({ control: form.control, name: ["roles", "profesionalId"] });
  const campo = campos(form, null);
  const invitar = useInvitar(useAlGuardar(alInvitar));
  return (
    <Dialogo titulo={e.invitar} alCerrar={cerrar}>
      <form noValidate className="space-y-4" onSubmit={form.handleSubmit((d) => invitar.mutate({ data: { ...d, profesionalId: d.profesionalId || null } }))}>
        <Campo etiqueta={e.email} type="email" autoComplete="off" {...campos(form, invitar.error)("email")} />
        <Roles registro={form.register("roles")} error={erroresDe(invitar.error).roles} />
        {roles.includes("PROFESIONAL") && libres.length > 0 && (
          <Seleccion etiqueta={e.agenda} {...campo("profesionalId")} error={erroresDe(invitar.error).profesionalId}>
            <option value="">{e.agendaNueva}</option>
            {libres.map((p) => (
              <option key={p.id} value={p.id}>
                {p.nombrePublico}
              </option>
            ))}
          </Seleccion>
        )}
        {roles.includes("PROFESIONAL") && !profesionalId && (
          <Campo etiqueta={e.nombreProfesional} ayuda={e.ayudaNombre} {...campo("nombreProfesional")} error={erroresDe(invitar.error).nombreProfesional} />
        )}
        <Pie error={invitar.error} ocupado={invitar.isPending} texto={e.enviar} cerrar={cerrar} />
      </form>
    </Dialogo>
  );
}

function CambiarRoles({ miembro, cerrar }: { miembro: MiembroVista; cerrar: () => void }) {
  const form = useForm({ defaultValues: { roles: miembro.roles } });
  const cambiar = useCambiarRoles(useAlGuardar(cerrar));
  return (
    <Dialogo titulo={miembro.nombre} alCerrar={cerrar}>
      <form noValidate className="space-y-4" onSubmit={form.handleSubmit((d) => cambiar.mutate({ id: miembro.id, data: d }))}>
        <Roles registro={form.register("roles")} error={erroresDe(cambiar.error).roles} />
        <Pie error={cambiar.error} ocupado={cambiar.isPending} texto={t.guardar} cerrar={cerrar} />
      </form>
    </Dialogo>
  );
}

function Suspender({ miembro, cerrar }: { miembro: MiembroVista; cerrar: () => void }) {
  const suspender = useSuspenderMiembro(useAlGuardar(cerrar));
  return (
    <Dialogo titulo={`${e.suspender}: ${miembro.nombre}`} alCerrar={cerrar}>
      <form
        className="space-y-4"
        onSubmit={(ev) => {
          ev.preventDefault();
          suspender.mutate({ id: miembro.id });
        }}
      >
        <p>{e.confirmarSuspender}</p>
        {miembro.roles.includes("PROFESIONAL") && <p>{e.sigueAgenda}</p>}
        <Pie error={suspender.error} ocupado={suspender.isPending} texto={e.suspender} cerrar={cerrar} />
      </form>
    </Dialogo>
  );
}

function Roles({ registro, error }: { registro: React.ComponentProps<"input">; error?: string }) {
  return (
    <Grupo titulo={e.roles} error={error}>
      {ROLES.map((r) => (
        <Opcion key={r} value={r} etiqueta={t.roles[r]} ayuda={e.ayudaRoles[r]} {...registro} />
      ))}
    </Grupo>
  );
}
