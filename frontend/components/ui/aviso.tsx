import { cn } from "@/lib/clases";

const tonos = {
  exito: "border-marca/30 bg-marca-suave text-marca-fuerte",
  alerta: "border-alerta/30 bg-alerta-suave text-alerta",
};

export function Aviso({ tono, children }: { tono: keyof typeof tonos; children: React.ReactNode }) {
  return (
    <div role="status" className={cn("rounded-lg border px-3 py-2.5 text-sm", tonos[tono])}>
      {children}
    </div>
  );
}

export function AvisoError({ children }: { children: React.ReactNode }) {
  return (
    <p role="alert" className="border-error/30 bg-error-suave text-error rounded-lg border px-3 py-2.5 text-sm">
      {children}
    </p>
  );
}
