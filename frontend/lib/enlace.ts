import { useSyncExternalStore } from "react";

const escuchar = (avisar: () => void) => {
  window.addEventListener("hashchange", avisar);
  return () => window.removeEventListener("hashchange", avisar);
};

/**
 * Código que trae un enlace enviado por correo. Va después de "#", que el navegador nunca envía al servidor.
 * Nulo mientras se carga la página; vacío si el enlace está incompleto.
 */
export function useCodigoDeEnlace() {
  return useSyncExternalStore(escuchar, () => window.location.hash.slice(1), () => null);
}
