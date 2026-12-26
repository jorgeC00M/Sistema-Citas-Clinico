"use client";

import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { useRouter } from "next/navigation";
import { useEffect, useState } from "react";
import { ErrorApi } from "@/lib/api/pedir";
import { alSalirEnOtraPestana } from "@/lib/sesion";

export function Proveedores({ children }: { children: React.ReactNode }) {
  const router = useRouter();
  const [cliente] = useState(
    () =>
      new QueryClient({
        defaultOptions: {
          queries: {
            staleTime: 30_000,
            // Repetir solo sirve si falló la red o el servidor.
            retry: (veces, error) => veces < 2 && !(error instanceof ErrorApi && error.estado >= 400 && error.estado < 500),
          },
        },
      }),
  );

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
