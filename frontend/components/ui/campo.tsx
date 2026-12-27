import { useId } from "react";
import { cn } from "@/lib/clases";

type Comunes = { etiqueta: string; ayuda?: string; error?: string };
type Atributos = { id: string; "aria-invalid": boolean; "aria-describedby"?: string; className: string };

/** Etiqueta, control y su ayuda o error, unidos para los lectores de pantalla. */
function Marco({ etiqueta, ayuda, error, className, control }: Comunes & { className?: string; control: (a: Atributos) => React.ReactNode }) {
  const id = useId();
  const nota = error ?? ayuda;
  return (
    <div className="space-y-1.5">
      <label htmlFor={id} className="block text-sm font-medium">
        {etiqueta}
      </label>
      {control({
        id,
        "aria-invalid": !!error,
        "aria-describedby": nota ? `${id}-nota` : undefined,
        className: cn("border-borde block min-h-11 w-full rounded-lg border bg-white px-3 text-base", error && "border-error", className),
      })}
      {nota && (
        <p id={`${id}-nota`} className={cn("text-sm", error ? "text-error" : "text-tenue")}>
          {nota}
        </p>
      )}
    </div>
  );
}

export function Campo({ etiqueta, ayuda, error, className, ...props }: React.ComponentProps<"input"> & Comunes) {
  return <Marco {...{ etiqueta, ayuda, error, className }} control={(a) => <input {...a} {...props} />} />;
}

export function Area({ etiqueta, ayuda, error, className, ...props }: React.ComponentProps<"textarea"> & Comunes) {
  return <Marco {...{ etiqueta, ayuda, error }} className={cn("py-2", className)} control={(a) => <textarea rows={3} {...a} {...props} />} />;
}

export function Seleccion({ etiqueta, ayuda, error, className, children, ...props }: React.ComponentProps<"select"> & Comunes) {
  return (
    <Marco
      {...{ etiqueta, ayuda, error, className }}
      control={(a) => (
        <select {...a} {...props}>
          {children}
        </select>
      )}
    />
  );
}

/** Casilla o círculo de opción, con toda la fila como zona para tocar. */
export function Opcion({ etiqueta, ayuda, ...props }: React.ComponentProps<"input"> & { etiqueta: string; ayuda?: string }) {
  const id = useId();
  return (
    <label className="border-borde has-checked:border-marca has-checked:bg-marca-suave flex min-h-11 cursor-pointer items-start gap-3 rounded-lg border px-3 py-2.5">
      <input type="checkbox" aria-describedby={ayuda ? `${id}-nota` : undefined} className="accent-marca mt-1 size-4 shrink-0" {...props} />
      <span>
        <span className="block">{etiqueta}</span>
        {ayuda && (
          <span id={`${id}-nota`} className="text-tenue block text-sm">
            {ayuda}
          </span>
        )}
      </span>
    </label>
  );
}

/** Grupo de opciones con un título común y su error. */
export function Grupo({ titulo, error, children }: { titulo: string; error?: string; children: React.ReactNode }) {
  return (
    <fieldset className="space-y-2">
      <legend className="mb-1.5 text-sm font-medium">{titulo}</legend>
      {children}
      {error && <p className="text-error text-sm">{error}</p>}
    </fieldset>
  );
}
