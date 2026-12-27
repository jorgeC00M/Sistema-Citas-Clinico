"use client";

import { useInfiniteQuery } from "@tanstack/react-query";
import { AvisoError } from "@/components/ui/aviso";
import { Boton } from "@/components/ui/boton";
import { Tarjeta } from "@/components/ui/tarjeta";
import { getVerAuditoriaQueryKey, verAuditoria } from "@/lib/api/generado";
import { fechaHora } from "@/lib/formato";
import { useClinicaActiva } from "@/lib/usar-sesion";
import { t } from "@/textos/es";

export default function PaginaActividad() {
  const { zona } = useClinicaActiva();
  const lista = useInfiniteQuery({
    queryKey: [...getVerAuditoriaQueryKey(), "paginas"],
    queryFn: ({ pageParam }) => verAuditoria(pageParam ? { cursor: pageParam } : undefined),
    initialPageParam: null as string | null,
    getNextPageParam: (pagina) => pagina.siguienteCursor,
  });
  return (
    <Tarjeta titulo={t.configuracion.secciones.actividad}>
      <p className="text-tenue">{t.actividad.ayuda}</p>
      {lista.error && <AvisoError>{lista.error.message}</AvisoError>}
      {lista.isPending && <p className="text-tenue">{t.cargando}</p>}
      <ul className="divide-borde divide-y">
        {lista.data?.pages
          .flatMap((x) => x.datos)
          .map((h) => (
            <li key={h.id} className="flex flex-wrap justify-between gap-x-4 py-3">
              <p>
                <span className="font-medium">{h.quien ?? t.actividad.sistema}</span>
                <span className="text-tenue"> · {t.actividad.acciones[h.accion] ?? h.accion}</span>
              </p>
              <p className="text-tenue text-sm">{fechaHora(h.creadoEn, zona)}</p>
            </li>
          ))}
      </ul>
      {lista.hasNextPage && (
        <Boton tipo="secundario" disabled={lista.isFetchingNextPage} onClick={() => lista.fetchNextPage()}>
          {t.verMas}
        </Boton>
      )}
    </Tarjeta>
  );
}
