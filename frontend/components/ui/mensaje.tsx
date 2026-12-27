import Link from "next/link";
import { Boton } from "@/components/ui/boton";

/** Final de un paso: qué pasó y a dónde seguir. */
export function Mensaje(p: { titulo: string; texto: string; enlace: string; boton: string }) {
  return (
    <div role="status" className="space-y-4">
      <h1 className="text-2xl font-semibold">{p.titulo}</h1>
      <p className="text-tenue">{p.texto}</p>
      <Boton asChild ancho="completo">
        <Link href={p.enlace}>{p.boton}</Link>
      </Boton>
    </div>
  );
}
