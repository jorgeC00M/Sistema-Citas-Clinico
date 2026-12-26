import { defineConfig } from "orval";

// Genera lib/api/generado.ts a partir del contrato del backend. No editar a mano lo generado.
export default defineConfig({
  citas: {
    input: "./openapi.json",
    output: {
      target: "./lib/api/generado.ts",
      client: "react-query",
      httpClient: "fetch",
      override: {
        mutator: { path: "./lib/api/pedir.ts", name: "pedir" },
        fetch: { includeHttpResponseReturnType: false },
      },
    },
  },
});
