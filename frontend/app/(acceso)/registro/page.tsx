import type { Metadata } from "next";
import { t } from "@/textos/es";
import { FormularioRegistro } from "./contenido";

export const metadata: Metadata = { title: t.registro.titulo };

export default function Pagina() {
  return <FormularioRegistro />;
}
