import type { PagoNuevo } from "@/lib/api/generado";
import { pedir } from "@/lib/api/pedir";

export const MAXIMO_BYTES = 5 * 1024 * 1024;

/** Da una dirección temporal al archivo. Devuelve cómo liberarla, para usarlo como `ref`. */
export function usarArchivo(archivo: Blob, poner: (url: string) => void) {
  const url = URL.createObjectURL(archivo);
  poner(url);
  return () => URL.revokeObjectURL(url);
}

/** El cliente generado no indica que `datos` es JSON, y el servidor lo exige. */
export function enviarPago(datos: PagoNuevo, archivo: File) {
  const cuerpo = new FormData();
  cuerpo.append("datos", new Blob([JSON.stringify(datos)], { type: "application/json" }));
  cuerpo.append("archivo", archivo);
  return pedir<void>("/api/v1/suscripcion/pagos", { method: "POST", body: cuerpo });
}
