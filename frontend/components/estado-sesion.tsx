import { AvisoError } from "@/components/ui/aviso";
import { Boton } from "@/components/ui/boton";
import { t } from "@/textos/es";

/** Lo que se ve mientras no se conoce al usuario. */
export function EstadoSesion({ error, reintentar }: { error: Error | null; reintentar: () => void }) {
  if (!error) return <p className="text-tenue p-6">{t.cargando}</p>;
  return (
    <div className="space-y-3 p-6">
      <AvisoError>{error.message}</AvisoError>
      <Boton tipo="secundario" onClick={reintentar}>
        {t.reintentar}
      </Boton>
    </div>
  );
}
