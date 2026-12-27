"use client";

import { useQueryClient } from "@tanstack/react-query";

/** Después de guardar algo que se ve en varias pantallas, vuelve a pedir lo que esté a la vista. */
export function useAlGuardar(despues?: () => void) {
  const consultas = useQueryClient();
  return {
    mutation: {
      onSuccess: async () => {
        await consultas.invalidateQueries();
        despues?.();
      },
    },
  };
}
