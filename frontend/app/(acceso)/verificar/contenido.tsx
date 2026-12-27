"use client";

import { useQueryClient } from "@tanstack/react-query";
import { AvisoError } from "@/components/ui/aviso";
import { Boton } from "@/components/ui/boton";
import { Mensaje } from "@/components/ui/mensaje";
import { useVerificarEmail } from "@/lib/api/generado";
import { useCodigoDeEnlace } from "@/lib/enlace";
import { t } from "@/textos/es";

/** Con un botón, no al abrir: algunos correos abren los enlaces solos para revisarlos y los gastarían. */
export function VerificarCorreo() {
  const token = useCodigoDeEnlace();
  const consultas = useQueryClient();
  const verificar = useVerificarEmail({ mutation: { onSuccess: () => consultas.clear() } });

  if (token === null) return <p className="text-tenue">{t.cargando}</p>;
  if (!token) {
    return <Mensaje titulo={t.restablecer.sinEnlaceTitulo} texto={t.verificar.sinEnlace} enlace="/ingresar" boton={t.ingresar.boton} />;
  }
  if (verificar.isSuccess) {
    return <Mensaje titulo={t.verificar.listoTitulo} texto={t.verificar.listo} enlace="/panel" boton={t.verificar.ir} />;
  }
  return (
    <div className="space-y-4">
      <h1 className="text-2xl font-semibold">{t.verificar.titulo}</h1>
      <p className="text-tenue">{t.verificar.ayuda}</p>
      {verificar.error && <AvisoError>{verificar.error.message}</AvisoError>}
      <Boton ancho="completo" disabled={verificar.isPending} onClick={() => verificar.mutate({ data: { token } })}>
        {t.verificar.boton}
      </Boton>
    </div>
  );
}
