"use client";

import { keepPreviousData, useInfiniteQuery } from "@tanstack/react-query";
import Link from "next/link";
import { useDeferredValue, useState } from "react";
import { AvisoError } from "@/components/ui/aviso";
import { Boton } from "@/components/ui/boton";
import { Campo, Opcion, Seleccion } from "@/components/ui/campo";
import { Etiqueta, Tarjeta } from "@/components/ui/tarjeta";
import { getListarClinicasQueryKey, listarClinicas, type ListarClinicasParams, useEspecialidades } from "@/lib/api/generado";
import { fecha } from "@/lib/formato";
import { t } from "@/textos/es";

const s = t.soporte;
const VACIOS = { texto: "", ciudad: "", estado: "", plan: "", especialidad: "", conPago: false };

export default function PaginaClinicas() {
  const [filtros, setFiltros] = useState(VACIOS);
  const aplicados = useDeferredValue(filtros);
  const especialidades = useEspecialidades();
  const parametros = Object.fromEntries(Object.entries(aplicados).filter(([, v]) => v)) as ListarClinicasParams;
  const lista = useInfiniteQuery({
    queryKey: [...getListarClinicasQueryKey(parametros), "paginas"],
    queryFn: ({ pageParam }) => listarClinicas({ ...parametros, ...(pageParam && { cursor: pageParam }) }),
    initialPageParam: null as string | null,
    getNextPageParam: (pagina) => pagina.siguienteCursor,
    placeholderData: keepPreviousData,
  });
  const filas = lista.data?.pages.flatMap((p) => p.datos) ?? [];
  const cambiar = (nombre: keyof typeof VACIOS) => ({
    value: filtros[nombre] as string,
    onChange: (e: React.ChangeEvent<HTMLInputElement | HTMLSelectElement>) => setFiltros({ ...filtros, [nombre]: e.target.value }),
  });

  return (
    <>
      <Tarjeta>
        <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
          <Campo etiqueta={s.buscar} type="search" {...cambiar("texto")} />
          <Campo etiqueta={s.ciudad} {...cambiar("ciudad")} />
          <Seleccion etiqueta={s.estado} {...cambiar("estado")}>
            <option value="">{s.todos}</option>
            <option value="ACTIVA">{s.estados.ACTIVA}</option>
            <option value="SUSPENDIDA">{s.estados.SUSPENDIDA}</option>
          </Seleccion>
          <Seleccion etiqueta={t.plan.plan} {...cambiar("plan")}>
            <option value="">{s.todos}</option>
            {Object.entries(t.planes).map(([codigo, nombre]) => (
              <option key={codigo} value={codigo}>
                {nombre}
              </option>
            ))}
          </Seleccion>
          <Seleccion etiqueta={s.especialidad} {...cambiar("especialidad")}>
            <option value="">{s.todas}</option>
            {especialidades.data?.map((e) => (
              <option key={e.codigo} value={e.codigo}>
                {e.nombre}
              </option>
            ))}
          </Seleccion>
        </div>
        <Opcion etiqueta={s.conPago} checked={filtros.conPago} onChange={(e) => setFiltros({ ...filtros, conPago: e.target.checked })} />
      </Tarjeta>
      {lista.error && <AvisoError>{lista.error.message}</AvisoError>}
      {lista.isPending && <p className="text-tenue">{t.cargando}</p>}
      {lista.isSuccess && filas.length === 0 && <p className="text-tenue">{s.vacio}</p>}
      <ul className="space-y-3">
        {filas.map((c) => (
          <li key={c.id}>
            <Link href={`/admin-plataforma/${c.id}`} className="border-borde hover:border-marca block space-y-1 rounded-xl border bg-white p-4">
              <span className="flex flex-wrap items-center gap-2">
                <span className="font-semibold">{c.nombre}</span>
                {c.pagoEnRevision && <Etiqueta tono="alerta">{s.pagoPorRevisar}</Etiqueta>}
                {c.estado !== "ACTIVA" && <Etiqueta tono="mal">{s.estados[c.estado]}</Etiqueta>}
              </span>
              <span className="text-tenue block text-sm">
                {[c.ciudad, nombrePlan(c.plan), t.plan.estados[c.estadoSuscripcion], c.fin && `${t.plan.hasta.toLowerCase()} ${fecha(c.fin)}`]
                  .filter(Boolean)
                  .join(" · ")}
              </span>
            </Link>
          </li>
        ))}
      </ul>
      {lista.hasNextPage && (
        <Boton tipo="secundario" disabled={lista.isFetchingNextPage} onClick={() => lista.fetchNextPage()}>
          {t.verMas}
        </Boton>
      )}
    </>
  );
}

const nombrePlan = (codigo: string) => (t.planes as Record<string, string>)[codigo] ?? codigo;
