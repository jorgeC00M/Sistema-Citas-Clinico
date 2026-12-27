import type { Metadata } from "next";
import { t } from "@/textos/es";
import { AceptarInvitacion } from "./contenido";

export const metadata: Metadata = { title: t.invitacion.boton };

export default function Pagina() {
  return <AceptarInvitacion />;
}
