"use client";

import { MutationCache, QueryCache, QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { useRouter } from "next/navigation";
import { useEffect, useState } from "react";
import { getYoQueryKey } from "@/lib/api/generado";
import { ErrorApi } from "@/lib/api/pedir";
import { alSalirEnOtraPestana } from "@/lib/sesion";

export function Proveedores({ children }: { children: React.ReactNode }) {
  const router = useRouter();
  const [cliente] = useState(() => {
    // Si le cambiaron los permisos, vuelve a preguntar cuáles tiene para que el menú sea el correcto.
    const alFallar = (error: Error) => {
      if (error instanceof ErrorApi && error.codigo === "SIN_PERMISO") {
        void nuevo.invalidateQueries({ queryKey: getYoQueryKey() });
      }
    };
    const nuevo = new QueryClient({
        queryCache: new QueryCache({ onError: alFallar }),
        mutationCache: new MutationCache({ onError: alFallar }),
        defaultOptions: {
          queries: {
            staleTime: 30_000,
            // Repetir solo sirve si falló la red o el servidor.
            retry: (veces, error) => veces < 2 && !(error instanceof ErrorApi && error.estado >= 400 && error.estado < 500),
          },
        },
      });
    return nuevo;
  });

  useEffect(
    () =>
      alSalirEnOtraPestana(() => {
        cliente.clear();
        router.replace("/ingresar");
      }),
    [cliente, router],
  );

  return <QueryClientProvider client={cliente}>{children}</QueryClientProvider>;
}
