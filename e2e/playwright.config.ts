import { defineConfig, devices } from "@playwright/test";

// Necesita el sistema corriendo en local con los datos de prueba (ver docs/desarrollo.md).
export default defineConfig({
  testDir: "./pruebas",
  fullyParallel: true,
  forbidOnly: !!process.env.CI,
  reporter: "list",
  use: { baseURL: process.env.APP_URL ?? "http://localhost:3000", locale: "es-BO", trace: "retain-on-failure" },
  projects: [
    { name: "computadora", use: { ...devices["Desktop Chrome"] } },
    {
      name: "celular",
      use: { ...devices["Desktop Chrome"], viewport: { width: 360, height: 740 }, hasTouch: true, isMobile: true },
    },
  ],
});
