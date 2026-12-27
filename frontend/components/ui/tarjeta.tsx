import { cn } from "@/lib/clases";

export function Tarjeta({ titulo, className, children }: { titulo?: string; className?: string; children: React.ReactNode }) {
  return (
    <section className={cn("border-borde space-y-4 rounded-xl border bg-white p-4 sm:p-6", className)}>
      {titulo && <h2 className="text-lg font-semibold">{titulo}</h2>}
      {children}
    </section>
  );
}

const tonos = {
  normal: "bg-fondo text-tenue",
  bien: "bg-marca-suave text-marca-fuerte",
  alerta: "bg-alerta-suave text-alerta",
  mal: "bg-error-suave text-error",
};

export function Etiqueta({ tono = "normal", children }: { tono?: keyof typeof tonos; children: React.ReactNode }) {
  return <span className={cn("inline-block rounded-md px-2 py-0.5 text-sm font-medium", tonos[tono])}>{children}</span>;
}
