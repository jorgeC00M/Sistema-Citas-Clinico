import type { NextConfig } from "next";

const cabeceras = [
  { key: "X-Content-Type-Options", value: "nosniff" },
  { key: "Referrer-Policy", value: "strict-origin-when-cross-origin" },
  { key: "Permissions-Policy", value: "camera=(), microphone=(), geolocation=()" },
  {
    key: "Content-Security-Policy",
    value: "frame-ancestors 'none'; base-uri 'self'; object-src 'none'; form-action 'self'",
  },
];

const config: NextConfig = {
  output: "standalone",
  poweredByHeader: false,
  // Next.js genera archivos de instrucciones para asistentes; las de este proyecto están en CLAUDE.md.
  agentRules: false,
  experimental: { agentUpgrade: false },
  headers: async () => [{ source: "/:ruta*", headers: cabeceras }],
  redirects: async () => [{ source: "/", destination: "/panel", permanent: false }],
  // Solo en desarrollo: en el servidor, el proxy envía /api directamente al backend.
  rewrites: async () =>
    process.env.NODE_ENV === "development"
      ? [{ source: "/api/:ruta*", destination: `${process.env.API_URL_INTERNA ?? "http://localhost:8080"}/api/:ruta*` }]
      : [],
};

export default config;
