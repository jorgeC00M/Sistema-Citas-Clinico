import { expect, test, type Page } from "@playwright/test";
import { correoNuevo, ingresar, registrar, seccion, sinDesborde } from "./ayuda";

const boton = (page: Page, name: string) => page.getByRole("button", { name, exact: true });

/** El mapa pide imágenes a OpenStreetMap: en las pruebas nunca se sale a internet. */
test.beforeEach(({ page }) => page.route("https://tile.openstreetmap.org/**", (r) => r.abort()));

/** Clínica con una profesional y su horario, para no repetir el asistente. */
async function clinicaConHorario(page: Page, request: Parameters<typeof registrar>[0], quien: string) {
  const email = correoNuevo(quien);
  await registrar(request, email, `Clínica de ${quien}`);
  await ingresar(page, email);
  await page.getByRole("link", { name: "Profesionales" }).click();
  await page.getByRole("button", { name: "Agregar profesional" }).click();
  await page.getByLabel("Nombre que verán los pacientes").fill("Ana Rojas");
  await page.getByLabel("Pediatría", { exact: true }).check();
  await boton(page, "Guardar").click();
  await page.getByRole("link", { name: /Ana Rojas/ }).click();
  await page.getByRole("link", { name: "Horario" }).click();
  await page.getByRole("button", { name: /Usar lunes a viernes/ }).click();
  await boton(page, "Guardar horario").click();
  await expect(page.getByText("Cambios guardados.")).toBeVisible();
}

test("el asistente deja una clínica lista: dirección, quién atiende, servicios y horario", async ({ page, request }) => {
  const email = correoNuevo("asistente");
  await registrar(request, email, "Clínica del Asistente");
  await ingresar(page, email);
  await page.getByRole("link", { name: "Continuar" }).click();
  await expect(page.getByRole("heading", { name: "Empecemos por tu clínica" })).toBeVisible();
  await boton(page, "Guardar").click();

  await expect(page.getByRole("heading", { name: "¿Dónde atiendes?" })).toBeVisible();
  await boton(page, "Guardar").click();
  await expect(page.getByText("Escribe la dirección.")).toBeVisible();
  await page.getByLabel("Dirección").fill("Av. América 500");
  await boton(page, "Marcar en el mapa").click();
  await expect(page.getByText("Toca el lugar exacto")).toBeVisible();
  await expect(page.locator(".leaflet-control-zoom")).toBeVisible();
  await page.getByLabel("Mapa para marcar la ubicación").click({ position: { x: 120, y: 120 } });
  await expect(page.getByText("Ubicación marcada.")).toBeVisible();
  await sinDesborde(page);
  await boton(page, "Guardar").click();

  await expect(page.getByRole("heading", { name: "¿Quién atiende?" })).toBeVisible();
  await page.getByLabel("Título").fill("Dra.");
  await page.getByLabel("Nombre que verán los pacientes").fill("Elena Quispe");
  await expect(page.getByLabel("Pediatría", { exact: true })).toBeChecked();
  await sinDesborde(page);
  await boton(page, "Guardar").click();

  await expect(page.getByRole("heading", { name: "¿Qué ofreces?" })).toBeVisible();
  await page.getByRole("checkbox").first().check();
  await sinDesborde(page);
  await boton(page, "Agregar elegidos").click();

  // 04 §8: Lun–Vie 09–13 y 15–19, Sáb 09–12.
  await expect(page.getByRole("heading", { name: "¿En qué horario?" })).toBeVisible();
  await page.getByRole("button", { name: /Usar lunes a viernes/ }).click();
  await page.getByRole("button", { name: "Agregar horas: Sábado" }).click();
  await page.getByLabel("Sábado 1: salida").fill("12:00");
  await sinDesborde(page);
  await boton(page, "Guardar horario").click();

  await expect(page.getByRole("heading", { name: /^Hola/ })).toBeVisible();
  await expect(page.getByText("Tu clínica está lista")).toBeVisible();
});

test("el horario se copia, avisa si se cruza y se puede preparar para otra fecha", async ({ page, request }) => {
  await clinicaConHorario(page, request, "horario");
  await page.getByLabel("Lunes 2: entrada").fill("12:00");
  await boton(page, "Guardar horario").click();
  await expect(page.getByText("El lunes 09:00–13:00 se cruza con 12:00–19:00.")).toBeVisible();
  await page.getByLabel("Lunes 2: entrada").fill("16:00");
  await page.getByRole("button", { name: "Copiar: Lunes" }).click();
  await page.getByRole("dialog").getByLabel("Sábado").check();
  await sinDesborde(page);
  await page.getByRole("dialog").getByRole("button", { name: "Copiar" }).click();
  await expect(page.getByLabel("Sábado 2: entrada")).toHaveValue("16:00");
  await page.getByLabel("Vale desde").fill("2099-01-05");
  await page.getByRole("button", { name: "Guardar desde el 05/01/2099" }).click();
  await expect(page.getByLabel("Horario", { exact: true })).toHaveValue("2099-01-05");
  await sinDesborde(page);
  await page.getByRole("button", { name: "Descartar este cambio" }).click();
  await expect(page.getByLabel("Lunes 2: entrada")).toHaveValue("15:00");
});

test("una ausencia y un feriado cambian la semana", async ({ page, request }) => {
  await clinicaConHorario(page, request, "ausencias");
  // Una semana siempre futura y con feriado nacional fijo: 1 de mayo de 2028, lunes.
  await page.clock.setFixedTime(new Date("2028-04-28T15:00:00Z"));
  await page.getByRole("link", { name: "Ausencias" }).click();
  await page.getByRole("button", { name: "Agregar ausencia" }).click();
  await page.getByLabel("Desde", { exact: true }).fill("2028-05-02");
  await page.getByLabel("Hasta (incluido)").fill("2028-05-01");
  await page.getByRole("dialog").getByRole("button", { name: "Guardar" }).click();
  await expect(page.getByText("Debe ser después del inicio.")).toBeVisible();
  await page.getByLabel("Hasta (incluido)").fill("2028-05-03");
  await page.getByLabel("Motivo (opcional)").fill("Congreso");
  await sinDesborde(page);
  await page.getByRole("dialog").getByRole("button", { name: "Guardar" }).click();
  await expect(page.getByText("02/05/2028 – 03/05/2028")).toBeVisible();

  await page.getByRole("link", { name: "Semana", exact: true }).click();
  await page.getByRole("button", { name: "Semana siguiente" }).click();
  const dia = (nombre: RegExp) => page.getByRole("listitem").filter({ hasText: nombre });
  await expect(dia(/lunes, 1 de mayo/i)).toContainText("No atiende");
  await expect(dia(/martes, 2 de mayo/i)).toContainText("No atiende");
  await expect(dia(/jueves, 4 de mayo/i)).toContainText("09:00–13:00");
  await sinDesborde(page);

  await page.getByRole("link", { name: "Configuración" }).click();
  await seccion(page, "Feriados");
  await page.getByLabel(/Atendemos en Día del Trabajo/).click();
  await expect(page.getByLabel(/Atendemos en Día del Trabajo/)).toBeChecked();
  await sinDesborde(page);
});

test("un servicio propio se corrige y se invita a quien ya tiene agenda", async ({ page, request }) => {
  await clinicaConHorario(page, request, "servicio");
  await page.getByRole("link", { name: "Configuración" }).click();
  await seccion(page, "Servicios");
  await page.getByRole("button", { name: "Crear uno propio" }).click();
  await page.getByLabel("Nombre del servicio").fill("Control del niño sano");
  await page.getByLabel("Precio en Bs (opcional)").fill("ciento");
  await page.getByRole("dialog").getByRole("button", { name: "Guardar" }).click();
  await expect(page.getByText("Escribe un monto, por ejemplo")).toBeVisible();
  await page.getByLabel("Precio en Bs (opcional)").fill("150,50");
  await page.getByLabel("Duración (minutos)").fill("1");
  await page.getByRole("dialog").getByRole("button", { name: "Guardar" }).click();
  await expect(page.getByText("Usa entre 5 y 480 minutos.")).toBeVisible();
  await page.getByLabel("Duración (minutos)").fill("30");
  await sinDesborde(page);
  await page.getByRole("dialog").getByRole("button", { name: "Guardar" }).click();
  await expect(page.getByText("30 minutos · Bs 150,50")).toBeVisible();

  await seccion(page, "Sedes");
  await expect(page.getByText("Sede principal")).toBeVisible();
  await sinDesborde(page);
  await seccion(page, "Equipo");
  await page.getByRole("button", { name: "Invitar a una persona" }).click();
  await page.getByLabel("Correo", { exact: true }).fill(correoNuevo("ana"));
  await page.getByRole("checkbox", { name: /^Profesional/ }).check();
  await page.getByLabel("¿Qué agenda usará?").selectOption({ label: "Ana Rojas" });
  await expect(page.getByLabel("Nombre de quien atenderá")).toBeHidden();
  await page.getByRole("button", { name: "Enviar invitación" }).click();
  await expect(page.getByText("Invitación enviada.")).toBeVisible();
});
