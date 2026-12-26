import type { Metadata } from "next";
import { t } from "@/textos/es";
import { FormularioIngresar } from "./contenido";

export const metadata: Metadata = { title: t.ingresar.titulo };

export default function Pagina() {
  return <FormularioIngresar />;
}
