import { beforeEach, describe, expect, it, vi } from "vitest";
import { ErrorApi, pedir } from "@/lib/api/pedir";
import { guardarToken, recordarClinica, renovar, tokenActual } from "@/lib/sesion";

const json = (estado: number, cuerpo: unknown) => new Response(JSON.stringify(cuerpo), { status: estado });
const vencida = () => json(401, { error: { codigo: "SESION_VENCIDA", mensaje: "Venció", detalles: {} } });

describe("sesión del navegador", () => {
  const red = vi.fn<typeof fetch>();

  beforeEach(() => {
    red.mockReset();
    vi.stubGlobal("fetch", red);
    guardarToken(null);
    recordarClinica(null);
  });

  it("renueva el token vencido y repite la petición una vez", async () => {
    guardarToken("viejo");
    red.mockResolvedValueOnce(vencida());
    red.mockResolvedValueOnce(json(200, { token: "nuevo" }));
    red.mockResolvedValueOnce(json(200, { nombre: "Ana" }));

    await expect(pedir("/api/v1/yo")).resolves.toEqual({ nombre: "Ana" });
    expect(new Headers(red.mock.calls[2]?.[1]?.headers).get("Authorization")).toBe("Bearer nuevo");
  });

  it("si muchas peticiones encuentran el token vencido, renueva una sola vez", async () => {
    red.mockImplementation(async (url) => (String(url).endsWith("/renovar") ? json(200, { token: "x" }) : json(200, {})));
    await Promise.all([pedir("/api/v1/a"), pedir("/api/v1/b"), pedir("/api/v1/c")]);
    expect(red.mock.calls.filter(([url]) => String(url).endsWith("/renovar"))).toHaveLength(1);
  });

  it("al renovar pide la clínica de esta pestaña", async () => {
    recordarClinica("clinica-a");
    red.mockResolvedValueOnce(json(200, { token: "x" }));
    await renovar();
    expect(red.mock.calls[0]?.[1]?.body).toBe(JSON.stringify({ organizacionId: "clinica-a" }));
  });

  it("con la sesión terminada devuelve el error 401", async () => {
    guardarToken("viejo");
    red.mockImplementation(async () => vencida());
    await expect(pedir("/api/v1/yo")).rejects.toMatchObject({ estado: 401, codigo: "SESION_VENCIDA" });
    expect(tokenActual()).toBeNull();
  });

  it("un corte de red no cierra la sesión", async () => {
    guardarToken("bueno");
    red.mockRejectedValue(new TypeError("sin red"));
    const error = await pedir("/api/v1/yo").catch((e: unknown) => e);
    expect(error).toBeInstanceOf(ErrorApi);
    expect((error as ErrorApi).estado).toBe(0);
    expect(tokenActual()).toBe("bueno");
  });
});
