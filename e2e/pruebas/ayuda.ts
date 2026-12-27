import { expect, type APIRequestContext, type Page } from "@playwright/test";

export const PASSWORD = "prueba-local-2027";
const BUZON = process.env.BUZON_URL ?? "http://localhost:8025";

export async function ingresar(page: Page, email: string, password = PASSWORD) {
  await page.goto("/ingresar");
  await page.getByLabel("Correo electrónico").fill(email);
  await page.getByLabel("Contraseña").fill(password);
  await page.getByRole("button", { name: "Ingresar" }).click();
}

export const sinDesborde = async (page: Page) =>
  expect(
    await page.evaluate(() => document.documentElement.scrollWidth <= document.documentElement.clientWidth),
    `desborda a lo ancho: ${page.url()}`,
  ).toBe(true);

const buscar = async (request: APIRequestContext, email: string) =>
  (await (await request.get(`${BUZON}/api/v1/search?query=to:${email}`)).json()).messages as { ID: string }[];

export const cuantosCorreos = async (request: APIRequestContext, email: string) => (await buscar(request, email)).length;

/** Espera un correo nuevo y devuelve el código de su enlace. */
export async function codigoDelCorreo(request: APIRequestContext, email: string, pagina: string, antes = 0) {
  await expect(async () => expect(await cuantosCorreos(request, email)).toBeGreaterThan(antes)).toPass({ timeout: 10_000 });
  const mensaje = await request.get(`${BUZON}/api/v1/message/${(await buscar(request, email))[0]!.ID}`);
  return new RegExp(`${pagina}#([\\w-]+)`).exec((await mensaje.json()).Text)![1]!;
}

/** Correo que no se repite entre corridas. */
export const correoNuevo = (quien: string) => `${quien}-${crypto.randomUUID()}@prueba.test`;

export const seccion = (page: Page, nombre: string) =>
  page.getByRole("navigation", { name: "Configuración" }).getByRole("link", { name: nombre }).click();

/** Clínica nueva para no depender de otras pruebas. */
export async function registrar(request: APIRequestContext, email: string, clinica: string) {
  const datos = { nombre: "Rosa", apellido: "Vargas", email, telefono: "71234567", password: PASSWORD, clinica };
  const r = await request.post("/api/v1/auth/registro", {
    data: { ...datos, tipo: "CLINICA", especialidad: "PEDIATRIA", ciudad: "Cochabamba" },
  });
  expect(r.status()).toBe(201);
}
