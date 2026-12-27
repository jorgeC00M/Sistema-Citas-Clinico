import { afterEach, expect, test, vi } from "vitest";
import { enviarPago } from "@/lib/api/archivos";
import { ErrorApi, pedir } from "@/lib/api/pedir";
import { guardarToken } from "@/lib/sesion";

afterEach(() => {
  vi.unstubAllGlobals();
  guardarToken(null);
});

test("registrarse o aceptar una invitación no intenta renovar una sesión que no existe", async () => {
  const red = vi.fn(async () => new Response(null, { status: 201 }));
  vi.stubGlobal("fetch", red);
  await pedir("/api/v1/auth/registro", { method: "POST" });
  await pedir("/api/v1/auth/invitacion/aceptar", { method: "POST" });
  await pedir("/api/v1/catalogos/especialidades");
  expect(red).toHaveBeenCalledTimes(3);
});

test("el comprobante viaja con sus datos marcados como JSON", async () => {
  guardarToken("x");
  let cuerpo: FormData | undefined;
  vi.stubGlobal("fetch", async (_: string, o: RequestInit) => {
    cuerpo = o.body as FormData;
    return new Response(null, { status: 201 });
  });
  await enviarPago({ plan: "CLINICA", periodo: "MENSUAL", metodo: "QR", referencia: null }, new File(["x"], "a.png"));
  expect((cuerpo!.get("datos") as Blob).type).toBe("application/json");
});

test("los errores por campo llegan a la pantalla", async () => {
  guardarToken("x");
  const respuesta = { error: { codigo: "DATOS_INVALIDOS", mensaje: "Revisa", detalles: { email: "No es válido." } } };
  vi.stubGlobal("fetch", async () => Response.json(respuesta, { status: 400 }));
  const error = await pedir("/api/v1/equipo/invitaciones").catch((e: ErrorApi) => e);
  expect((error as ErrorApi).detalles.email).toBe("No es válido.");
});
