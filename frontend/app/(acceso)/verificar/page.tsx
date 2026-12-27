import type { Metadata } from "next";
import { t } from "@/textos/es";
import { VerificarCorreo } from "./contenido";

export const metadata: Metadata = { title: t.verificar.titulo };

export default function Pagina() {
  return <VerificarCorreo />;
}
