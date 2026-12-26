import type { Metadata, Viewport } from "next";
import { Proveedores } from "@/components/proveedores";
import { t } from "@/textos/es";
import "./estilos.css";

export const metadata: Metadata = {
  title: { default: t.producto, template: `%s · ${t.producto}` },
  robots: { index: false },
};

export const viewport: Viewport = { themeColor: "#0f766e" };

export default function Raiz({ children }: { children: React.ReactNode }) {
  return (
    <html lang="es-BO">
      <body>
        <Proveedores>{children}</Proveedores>
      </body>
    </html>
  );
}
