import { Slot } from "@radix-ui/react-slot";
import { cva, type VariantProps } from "class-variance-authority";
import { cn } from "@/lib/clases";

const estilos = cva(
  "inline-flex min-h-11 cursor-pointer items-center justify-center gap-2 rounded-lg px-4 text-base font-medium transition-colors disabled:cursor-default disabled:opacity-60",
  {
    variants: {
      tipo: {
        principal: "bg-marca text-white hover:bg-marca-fuerte",
        secundario: "border border-borde bg-white hover:bg-fondo",
        peligro: "border-error/40 text-error border bg-white hover:bg-error-suave",
        enlace: "text-marca-fuerte px-0 underline-offset-4 hover:underline",
      },
      ancho: { completo: "w-full", auto: "" },
    },
    defaultVariants: { tipo: "principal", ancho: "auto" },
  },
);

type Props = React.ComponentProps<"button"> & VariantProps<typeof estilos> & { asChild?: boolean };

export function Boton({ className, tipo, ancho, asChild, ...props }: Props) {
  const Etiqueta = asChild ? Slot : "button";
  return <Etiqueta className={cn(estilos({ tipo, ancho }), className)} {...props} />;
}
