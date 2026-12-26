import { useId } from "react";
import { cn } from "@/lib/clases";

type Props = React.ComponentProps<"input"> & { etiqueta: string; ayuda?: string; error?: string };

export function Campo({ etiqueta, ayuda, error, className, ...props }: Props) {
  const id = useId();
  const nota = error ?? ayuda;
  return (
    <div className="space-y-1.5">
      <label htmlFor={id} className="block text-sm font-medium">
        {etiqueta}
      </label>
      <input
        id={id}
        aria-invalid={!!error}
        aria-describedby={nota ? `${id}-nota` : undefined}
        className={cn(
          "border-borde block min-h-11 w-full rounded-lg border bg-white px-3 text-base",
          error && "border-error",
          className,
        )}
        {...props}
      />
      {nota && (
        <p id={`${id}-nota`} className={cn("text-sm", error ? "text-error" : "text-tenue")}>
          {nota}
        </p>
      )}
    </div>
  );
}
