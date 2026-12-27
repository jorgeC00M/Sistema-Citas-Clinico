import { AvisoError } from "@/components/ui/aviso";
import { Boton } from "@/components/ui/boton";
import { erroresDe } from "@/lib/formulario";
import { t } from "@/textos/es";

/** Error general y botones de un formulario. */
export function Pie(p: { error: Error | null; ocupado: boolean; texto?: string; cerrar?: () => void }) {
  return (
    <>
      <ErrorGeneral error={p.error} />
      <div className="flex flex-wrap justify-end gap-3">
        {p.cerrar && (
          <Boton type="button" tipo="secundario" onClick={p.cerrar}>
            {t.cancelar}
          </Boton>
        )}
        <Boton type="submit" disabled={p.ocupado}>
          {p.texto ?? (p.ocupado ? t.guardando : t.guardar)}
        </Boton>
      </div>
    </>
  );
}

/** Solo si el error no pertenece a un campo, que ya lo muestra. */
export function ErrorGeneral({ error }: { error: Error | null }) {
  return error && Object.keys(erroresDe(error)).length === 0 ? <AvisoError>{error.message}</AvisoError> : null;
}
