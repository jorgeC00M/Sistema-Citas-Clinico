import { t } from "@/textos/es";
import { renovar, tokenActual } from "@/lib/sesion";

/** Error con el formato único de la API (TRV-03). */
export class ErrorApi extends Error {
  constructor(
    readonly estado: number,
    readonly codigo: string,
    mensaje: string,
    readonly detalles: Record<string, string> = {},
  ) {
    super(mensaje);
  }
}

/** Tipo de error de los hooks generados: orval lo busca con este nombre. */
// eslint-disable-next-line @typescript-eslint/no-unused-vars
export type ErrorType<Cuerpo> = ErrorApi;

const PUBLICAS = /^\/api\/v1\/auth\/(login|renovar|salir|recuperar|restablecer)$/;

/** Lo usa todo el cliente generado. Si el token venció, lo renueva y repite la petición una vez. */
export async function pedir<T>(url: string, opciones: RequestInit = {}): Promise<T> {
  const publica = PUBLICAS.test(url);
  let respuesta: Response;
  try {
    if (!publica && !tokenActual()) await renovar();
    respuesta = await enviar(url, opciones, publica);
    if (respuesta.status === 401 && !publica && (await renovar())) {
      respuesta = await enviar(url, opciones, publica);
    }
  } catch {
    throw new ErrorApi(0, "SIN_CONEXION", t.errorRed);
  }
  if (respuesta.status === 204 || respuesta.headers.get("content-length") === "0") return undefined as T;
  const texto = await respuesta.text();
  const cuerpo = leer(texto);
  if (!respuesta.ok) {
    const error = cuerpo?.error;
    throw new ErrorApi(respuesta.status, error?.codigo ?? "ERROR", error?.mensaje ?? t.errorRed, error?.detalles);
  }
  return cuerpo as T;
}

function enviar(url: string, opciones: RequestInit, publica: boolean) {
  const cabeceras = new Headers(opciones.headers);
  const token = tokenActual();
  if (token && !publica) cabeceras.set("Authorization", `Bearer ${token}`);
  return fetch(url, { ...opciones, headers: cabeceras });
}

function leer(texto: string) {
  try {
    return texto ? JSON.parse(texto) : undefined;
  } catch {
    return undefined;
  }
}
