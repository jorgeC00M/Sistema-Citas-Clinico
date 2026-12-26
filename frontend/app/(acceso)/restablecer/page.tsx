import type { Metadata } from "next";
import { t } from "@/textos/es";
import { FormularioRestablecer } from "./contenido";

export const metadata: Metadata = { title: t.restablecer.titulo };

export default function Pagina() {
  return <FormularioRestablecer />;
}
