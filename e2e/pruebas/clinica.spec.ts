import { expect, test, type APIRequestContext, type Page } from "@playwright/test";
import { codigoDelCorreo, correoNuevo, ingresar, PASSWORD, sinDesborde } from "./ayuda";

const PNG = Buffer.from("iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNkYPhfDwAChwGA60e6kgAAAABJRU5ErkJggg==", "base64");

const seccion = (page: Page, nombre: string) =>
  page.getByRole("navigation", { name: "Configuración" }).getByRole("link", { name: nombre }).click();

/** Clínica nueva para no depender de otras pruebas. */
async function registrar(request: APIRequestContext, email: string, clinica: string) {
  const datos = { nombre: "Rosa", apellido: "Vargas", email, telefono: "71234567", password: PASSWORD, clinica };
  const r = await request.post("/api/v1/auth/registro", {
    data: { ...datos, tipo: "CLINICA", especialidad: "PEDIATRIA", ciudad: "Sucre" },
  });
  expect(r.status()).toBe(201);
}

test("registra una clínica, confirma el correo e invita a alguien que luego pierde el acceso", async ({ page, request, browser }, info) => {
  const email = correoNuevo("rosa");
  await page.goto("/registro");
  await page.getByRole("button", { name: "Crear cuenta" }).click();
  await expect(page.getByText("Completa este dato.").first()).toBeVisible();
  await page.getByLabel("Una clínica").check();
  await page.getByLabel("Nombre del consultorio o clínica").fill("Clínica Los Andes");
  await page.getByLabel("Especialidad principal").selectOption({ label: "Pediatría" });
  await page.getByLabel("Ciudad").fill("Sucre");
  await page.getByLabel("Tu nombre").fill("Rosa");
  await page.getByLabel("Tu apellido").fill("Vargas");
  await page.getByLabel("Celular").fill("123");
  await page.getByLabel("Correo electrónico").fill(email);
  await page.getByLabel("Contraseña").fill(PASSWORD);
  await page.getByRole("button", { name: "Crear cuenta" }).click();
  await expect(page.getByLabel("Celular")).toHaveAttribute("aria-invalid", "true");
  await sinDesborde(page);
  await page.getByLabel("Celular").fill("71234567");
  await page.getByRole("button", { name: "Crear cuenta" }).click();

  await expect(page.getByRole("heading", { name: "Empecemos por tu clínica" })).toBeVisible();
  await page.locator('input[type="file"]').setInputFiles({ name: "logo.png", mimeType: "image/png", buffer: PNG });
  const logo = page.getByRole("img", { name: "Logo de tu clínica" });
  await expect(logo).toBeVisible();
  expect(await logo.evaluate((i: HTMLImageElement) => i.naturalWidth)).toBeGreaterThan(0);
  await sinDesborde(page);
  await page.getByRole("button", { name: "Guardar" }).click();
  await expect(page.getByRole("heading", { name: "Hola, Rosa" })).toBeVisible();
  await expect(page.getByText("Completa los datos de tu clínica")).toBeHidden();

  await expect(page.getByText("Confirma tu correo con el enlace")).toBeVisible();
  await page.goto(`/verificar#${await codigoDelCorreo(request, email, "verificar")}`);
  await page.getByRole("button", { name: "Confirmar mi correo" }).click();
  await page.getByRole("link", { name: "Ir a mi clínica" }).click();
  await expect(page.getByRole("heading", { name: "Hola, Rosa" })).toBeVisible();
  await expect(page.getByText("Confirma tu correo con el enlace")).toBeHidden();

  // Invita
  const deJuan = correoNuevo("juan");
  await page.getByRole("link", { name: "Configuración" }).click();
  await seccion(page, "Equipo");
  await page.getByRole("button", { name: "Invitar a una persona" }).click();
  await page.getByRole("dialog").getByRole("button", { name: "Enviar invitación" }).click();
  await expect(page.getByText("Elige al menos un rol.")).toBeVisible();
  await page.getByLabel("Correo", { exact: true }).fill(deJuan);
  await page.getByLabel("Recepción").check();
  await sinDesborde(page);
  await page.getByRole("button", { name: "Enviar invitación" }).click();
  await expect(page.getByRole("dialog")).toBeHidden();
  await expect(page.getByText(deJuan)).toBeVisible();

  // Acepta en otro navegador
  const otro = await browser.newContext({ ...info.project.use });
  const juan = await otro.newPage();
  await juan.goto(`/invitacion#${await codigoDelCorreo(request, deJuan, "invitacion")}`);
  await expect(juan.getByRole("heading", { name: "Te invitaron a Clínica Los Andes" })).toBeVisible();
  await juan.getByLabel("Tu nombre").fill("Juan");
  await juan.getByLabel("Tu apellido").fill("Flores");
  await juan.getByLabel("Contraseña").fill(PASSWORD);
  await juan.getByRole("button", { name: "Aceptar invitación" }).click();
  await expect(juan.getByRole("heading", { name: "Hola, Juan" })).toBeVisible();
  await expect(juan.getByRole("link", { name: "Configuración" })).toBeHidden();
  await juan.goto("/panel/configuracion/equipo");
  await expect(juan.getByText("Solo un administrador de la clínica")).toBeVisible();

  // Le quitan el acceso
  await page.reload();
  await page.getByRole("button", { name: "Quitar acceso" }).click();
  await page.getByRole("dialog").getByRole("button", { name: "Quitar acceso" }).click();
  await expect(page.getByText("Sin acceso")).toBeVisible();
  await juan.goto("/panel");
  await expect(juan.getByRole("heading", { name: "Aún no perteneces a ninguna clínica" })).toBeVisible();
  await otro.close();

  await seccion(page, "Actividad");
  await expect(page.getByText("Quitó el acceso a una persona")).toBeVisible();
  await sinDesborde(page);
});

test("paga su plan y soporte lo confirma", async ({ page, request, browser }, info) => {
  const email = correoNuevo("pago");
  const nombre = `Clínica ${crypto.randomUUID().slice(0, 8)}`;
  await registrar(request, email, nombre);
  await ingresar(page, email);
  await page.getByRole("link", { name: "Configuración" }).click();
  await seccion(page, "Plan");
  await expect(page.getByText("Prueba gratuita")).toBeVisible();
  await page.getByLabel("Plan", { exact: true }).selectOption({ label: "Clínica" });
  await expect(page.getByText("Bs 350", { exact: true })).toBeVisible();
  await page.getByRole("button", { name: "Enviar comprobante" }).click();
  await expect(page.getByText("Sube el comprobante.", { exact: true })).toBeVisible();
  await page.getByLabel("Comprobante").setInputFiles({ name: "pago.png", mimeType: "image/png", buffer: PNG });
  await sinDesborde(page);
  await page.getByRole("button", { name: "Enviar comprobante" }).click();
  await expect(page.getByText("Tu pago está en revisión")).toBeVisible();

  const otro = await browser.newContext({ ...info.project.use });
  const soporte = await otro.newPage();
  await ingresar(soporte, "soporte@prollajta.test");
  await soporte.getByLabel("Buscar por nombre").fill(nombre);
  await sinDesborde(soporte);
  await soporte.getByRole("link", { name: new RegExp(nombre) }).click();
  await soporte.getByRole("button", { name: "Ver comprobante" }).click();
  const imagen = soporte.getByRole("img", { name: "Comprobante" });
  await expect.poll(() => imagen.evaluate((i: HTMLImageElement) => i.naturalWidth)).toBeGreaterThan(0);
  await soporte.getByRole("button", { name: "Cerrar" }).click();
  await soporte.getByRole("button", { name: "Confirmar pago" }).click();
  await expect(soporte.getByText("Confirmado")).toBeVisible();
  await soporte.getByRole("button", { name: "Suspender clínica" }).click();
  await soporte.getByLabel(/Motivo de la suspensión/).fill("Prueba de suspensión");
  await soporte.getByRole("dialog").getByRole("button", { name: "Suspender clínica" }).click();
  await expect(soporte.getByText("Suspendida")).toBeVisible();
  await sinDesborde(soporte);
  await otro.close();

  await page.reload();
  await expect(page.getByText("Al día")).toBeVisible();
  await expect(page.getByText("está suspendida")).toBeVisible();
});

test("cambia las reglas de reserva y explica un valor fuera de rango", async ({ page, request }) => {
  const email = correoNuevo("reglas");
  await registrar(request, email, "Clínica de Reglas");
  await ingresar(page, email);
  await page.getByRole("link", { name: "Configuración" }).click();
  await seccion(page, "Reservas");
  const horas = page.getByLabel("Cancelar o reprogramar hasta (horas) antes");
  await horas.fill("500");
  await page.getByRole("button", { name: "Guardar" }).click();
  await expect(page.getByText("Usa un número entre 0 y 168.")).toBeVisible();
  await horas.fill("24");
  await page.getByRole("button", { name: "Guardar" }).click();
  await expect(page.getByText("Cambios guardados.")).toBeVisible();
  await sinDesborde(page);
  await page.reload();
  await expect(horas).toHaveValue("24");
});
