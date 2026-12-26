import type { Metadata } from "next";
import { t } from "@/textos/es";
import { FormularioRecuperar } from "./contenido";

export const metadata: Metadata = { title: t.recuperar.titulo };

export default function Pagina() {
  return <FormularioRecuperar />;
}
