import type { FieldValues, Path, UseFormReturn } from "react-hook-form";
import { ErrorApi } from "@/lib/api/pedir";

export const erroresDe = (error: unknown) => (error instanceof ErrorApi ? error.detalles : {});

/** Une cada campo con su error, venga de la pantalla o del servidor. */
export function campos<T extends FieldValues, S>(form: UseFormReturn<T, unknown, S>, error: unknown) {
  const delServidor = erroresDe(error);
  return (nombre: Path<T>) => ({
    ...form.register(nombre),
    error: (form.formState.errors[nombre]?.message as string | undefined) ?? delServidor[nombre],
  });
}
