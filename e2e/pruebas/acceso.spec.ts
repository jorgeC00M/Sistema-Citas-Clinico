import { expect, test, type Page } from "@playwright/test";

const PASSWORD = "prueba-local-2027";

async function ingresar(page: Page, email: string, password = PASSWORD) {
  await page.goto("/ingresar");
  await page.getByLabel("Correo electrónico").fill(email);
  await page.getByLabel("Contraseña").fill(password);
  await page.getByRole("button", { name: "Ingresar" }).click();
}

const sinDesborde = (page: Page) =>
  page.evaluate(() => document.documentElement.scrollWidth <= document.documentElement.clientWidth);

test("entra, recarga sin perder la sesión y sale", async ({ page }) => {
  await ingresar(page, "ana@sonrisas.test");
  await expect(page.getByRole("heading", { name: "Hola, Ana" })).toBeVisible();
  await expect(page.getByText("Dental Sonrisas")).toBeVisible();
  expect(await sinDesborde(page)).toBe(true);

  await page.reload();
  await expect(page.getByRole("heading", { name: "Hola, Ana" })).toBeVisible();

  await page.getByRole("button", { name: "Salir" }).click();
  await expect(page).toHaveURL(/\/ingresar$/);
  await page.goto("/panel");
  await expect(page).toHaveURL(/\/ingresar$/);
});

test("explica qué falta y qué salió mal", async ({ page }) => {
  await page.goto("/ingresar");
  await page.getByRole("button", { name: "Ingresar" }).click();
  await expect(page.getByText("Escribe tu correo.")).toBeVisible();
  await ingresar(page, "nadie@prueba.test", "no-es-esta");
  await expect(page.getByRole("alert").filter({ hasText: "no son correctos" })).toBeVisible();
  expect(await sinDesborde(page)).toBe(true);
});

test("quien trabaja en dos clínicas elige y cambia; cada pestaña conserva la suya", async ({ page, context }) => {
  await ingresar(page, "luis@sonrisas.test");
  await expect(page.getByRole("heading", { name: "¿En qué clínica vas a trabajar?" })).toBeVisible();
  expect(await sinDesborde(page)).toBe(true);
  await page.getByRole("button", { name: /Dental Sonrisas/ }).click();
  const activa = (p: Page) => p.getByLabel("Cambiar de clínica").locator("option:checked");
  await expect(activa(page)).toHaveText("Dental Sonrisas");

  const otra = await context.newPage();
  await otra.goto("/panel");
  await otra.getByLabel("Cambiar de clínica").selectOption({ label: "Consultorio Dr. López" });
  await expect(activa(otra)).toHaveText("Consultorio Dr. López");

  await Promise.all([page.reload(), otra.reload()]);
  await expect(activa(page)).toHaveText("Dental Sonrisas");
  await expect(activa(otra)).toHaveText("Consultorio Dr. López");

  await otra.getByRole("button", { name: "Salir" }).click();
  await expect(page, "salir en una pestaña cierra las demás").toHaveURL(/\/ingresar$/);
});

test("recupera la contraseña con el enlace del correo", async ({ page, request }, info) => {
  // Cada proyecto usa otra cuenta, para poder correr a la vez.
  const email = info.project.name === "celular" ? "carla@sonrisas.test" : "mario@drlopez.test";
  const buzon = process.env.BUZON_URL ?? "http://localhost:8025";
  const buscar = async () =>
    (await (await request.get(`${buzon}/api/v1/search?query=to:${email}`)).json()).messages as { ID: string }[];
  const antes = (await buscar()).length;

  await page.goto("/recuperar");
  await page.getByLabel("Correo electrónico").fill(email);
  await page.getByRole("button", { name: "Enviar enlace" }).click();
  await expect(page.getByRole("heading", { name: "Revisa tu correo" })).toBeVisible();

  await expect(async () => expect((await buscar()).length).toBeGreaterThan(antes)).toPass({ timeout: 10_000 });
  const mensaje = await request.get(`${buzon}/api/v1/message/${(await buscar())[0]!.ID}`);
  const codigo = /restablecer#([\w-]+)/.exec((await mensaje.json()).Text)![1];

  await page.goto(`/restablecer#${codigo}`);
  await page.getByLabel("Contraseña nueva").fill("password123");
  await page.getByRole("button", { name: "Guardar contraseña" }).click();
  await expect(page.getByText("Esa contraseña es muy común. Elige otra.")).toBeVisible();
  // Vuelve a la misma contraseña para que la prueba se pueda repetir.
  await page.getByLabel("Contraseña nueva").fill(PASSWORD);
  await page.getByRole("button", { name: "Guardar contraseña" }).click();
  await page.getByRole("link", { name: "Ingresar" }).click();
  await ingresar(page, email);
  await expect(page.getByRole("heading", { name: /^Hola/ })).toBeVisible();
});
