import type { Metadata } from "next";
import { t } from "@/textos/es";
import { ElegirClinica } from "./contenido";

export const metadata: Metadata = { title: t.clinica.titulo };

export default function Pagina() {
  return <ElegirClinica />;
}
