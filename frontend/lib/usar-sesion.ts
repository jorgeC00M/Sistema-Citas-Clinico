"use client";

import { useQueryClient } from "@tanstack/react-query";
import { useRouter } from "next/navigation";
import { useEffect } from "react";
import { elegir, salir, useLogin, useYo } from "@/lib/api/generado";
import { ErrorApi } from "@/lib/api/pedir";
import { guardarToken, olvidarSesion, recordarClinica } from "@/lib/sesion";

/** Usuario actual. Si no hay sesión, lleva a la pantalla de ingreso. */
export function useSesion() {
  const router = useRouter();
  const yo = useYo();
  const sinSesion = yo.error instanceof ErrorApi && yo.error.estado === 401;

  useEffect(() => {
    if (sinSesion) router.replace("/ingresar");
  }, [sinSesion, router]);

  return { yo: yo.data, error: sinSesion ? null : yo.error, reintentar: () => yo.refetch() };
}

/** Ingresa y abre la pantalla indicada. */
export function useEntrar(destino: string) {
  const router = useRouter();
  const consultas = useQueryClient();
  return useLogin({
    mutation: {
      onSuccess: (acceso) => {
        consultas.clear();
        recordarClinica(null);
        guardarToken(acceso.token);
        router.replace(destino);
      },
    },
  });
}

/** La clínica activa y lo que la persona puede hacer en ella. Solo dentro del panel, que ya cargó la sesión. */
export function useClinicaActiva() {
  const { yo } = useSesion();
  const clinica = yo?.clinicas.find((c) => c.id === yo.clinicaActivaId);
  return { yo, clinica, zona: clinica?.zonaHoraria, puede: (permiso: string) => !!yo?.permisos.includes(permiso) };
}

export function useAccionesSesion() {
  const router = useRouter();
  const consultas = useQueryClient();
  return {
    async cambiarClinica(id: string) {
      const acceso = await elegir({ organizacionId: id });
      recordarClinica(id);
      guardarToken(acceso.token);
      // Nada de la clínica anterior puede quedar en pantalla.
      consultas.clear();
      router.replace("/panel");
    },
    async cerrar() {
      await salir();
      olvidarSesion();
      consultas.clear();
      router.replace("/ingresar");
    },
  };
}
