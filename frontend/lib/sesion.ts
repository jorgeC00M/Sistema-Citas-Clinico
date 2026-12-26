/**
 * Sesión del navegador (USR-01, USR-02). El access token vive solo en memoria; el refresh token, en una cookie que
 * JavaScript no puede leer.
 */

const CLAVE_CLINICA = "citas.clinica";
const CANDADO = "citas.renovar";

let token: string | null = null;
let renovando: Promise<boolean> | null = null;

const canal = typeof BroadcastChannel === "undefined" ? null : new BroadcastChannel("citas.sesion");

export const tokenActual = () => token;

export function guardarToken(nuevo: string | null) {
  token = nuevo;
}

/** Cada pestaña recuerda su clínica: al renovar no debe pasar a la que se eligió en otra. */
export const clinicaDePestana = () => sessionStorage.getItem(CLAVE_CLINICA);

export function recordarClinica(id: string | null) {
  if (id) sessionStorage.setItem(CLAVE_CLINICA, id);
  else sessionStorage.removeItem(CLAVE_CLINICA);
}

/** Devuelve falso si la sesión terminó. Si falla la red, lanza el error: no es motivo para cerrar la sesión. */
export function renovar(): Promise<boolean> {
  renovando ??= deAUna(pedirRenovacion).finally(() => {
    renovando = null;
  });
  return renovando;
}

/** Las pestañas comparten la cookie: el candado evita que dos la renueven a la vez. */
function deAUna(tarea: () => Promise<boolean>): Promise<boolean> {
  return navigator.locks ? navigator.locks.request(CANDADO, tarea) : tarea();
}

async function pedirRenovacion(): Promise<boolean> {
  const respuesta = await fetch("/api/v1/auth/renovar", {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ organizacionId: clinicaDePestana() }),
  });
  if (respuesta.status === 401) {
    token = null;
    return false;
  }
  if (!respuesta.ok) throw new Error(`renovar: ${respuesta.status}`);
  token = ((await respuesta.json()) as { token: string }).token;
  return true;
}

/** Borra la sesión de esta pestaña y avisa a las demás. */
export function olvidarSesion() {
  token = null;
  recordarClinica(null);
  canal?.postMessage("salir");
}

export function alSalirEnOtraPestana(accion: () => void) {
  const escuchar = () => {
    token = null;
    recordarClinica(null);
    accion();
  };
  canal?.addEventListener("message", escuchar);
  return () => canal?.removeEventListener("message", escuchar);
}
