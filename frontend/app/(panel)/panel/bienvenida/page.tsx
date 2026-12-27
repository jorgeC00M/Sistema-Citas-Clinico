"use client";

import Link from "next/link";
import { useRouter, useSearchParams } from "next/navigation";
import { Suspense, useState } from "react";
import { DatosClinica } from "@/components/clinica/datos";
import { LogoClinica } from "@/components/clinica/logo";
import { EditorHorario } from "@/components/profesionales/editor-horario";
import { FormularioProfesional, FotoProfesional } from "@/components/profesionales/formulario-profesional";
import { FormularioSede } from "@/components/profesionales/formulario-sede";
import { ElegirPlantillas } from "@/components/profesionales/servicios";
import { SoloCon } from "@/components/solo-con";
import { Boton } from "@/components/ui/boton";
import { Seleccion } from "@/components/ui/campo";
import { Tarjeta } from "@/components/ui/tarjeta";
import { useDatos, useProfesionales, useSedes } from "@/lib/api/generado";
import { t } from "@/textos/es";

const b = t.bienvenida;
type Paso = { titulo: string; ayuda: string; Contenido: (p: { seguir: () => void }) => React.ReactNode };

const pasos: Paso[] = [
  { ...b.clinica, Contenido: Clinica },
  { ...b.sede, Contenido: Sede },
  { ...b.profesional, Contenido: Profesional },
  { ...b.servicios, Contenido: Servicios },
  { ...b.horario, Contenido: Horario },
];

export default function Bienvenida() {
  return (
    <SoloCon permiso="configuracion.organizacion">
      <Suspense>
        <Asistente />
      </Suspense>
    </SoloCon>
  );
}

/** Configuración inicial (PLT-03). Cada paso se guarda por separado: se puede dejar y retomar. Publicar llega en M5. */
function Asistente() {
  const router = useRouter();
  const n = Math.min(Math.max(Number(useSearchParams().get("paso")) || 1, 1), pasos.length);
  const { titulo, ayuda, Contenido } = pasos[n - 1]!;
  const ultimo = n === pasos.length;
  const destino = ultimo ? "/panel" : `/panel/bienvenida?paso=${n + 1}`;
  return (
    <>
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div>
          <p className="text-tenue text-sm">
            {b.paso} {n} {t.plan.de} {pasos.length}
          </p>
          <h1 className="text-2xl font-semibold">{titulo}</h1>
          <p className="text-tenue mt-1">{ayuda}</p>
        </div>
        <Boton asChild tipo="enlace">
          <Link href="/panel">{b.omitir}</Link>
        </Boton>
      </div>
      <Contenido seguir={() => router.push(destino)} />
      <div className="flex flex-wrap justify-between gap-3">
        {n > 1 ? (
          <Boton asChild tipo="enlace">
            <Link href={`/panel/bienvenida?paso=${n - 1}`}>{b.atras}</Link>
          </Boton>
        ) : (
          <span />
        )}
        <Boton asChild tipo="enlace">
          <Link href={destino}>{ultimo ? b.terminar : b.saltar}</Link>
        </Boton>
      </div>
    </>
  );
}

function Clinica({ seguir }: { seguir: () => void }) {
  return (
    <>
      <LogoClinica />
      <DatosClinica alGuardar={seguir} />
    </>
  );
}

function Sede({ seguir }: { seguir: () => void }) {
  const sede = useSedes().data?.find((s) => s.activa);
  return <Tarjeta>{sede ? <FormularioSede key={sede.version} sede={sede} alGuardar={seguir} /> : <p className="text-tenue">{t.cargando}</p>}</Tarjeta>;
}

const useQuienes = () => useProfesionales().data?.profesionales.filter((p) => p.activo);

function Profesional({ seguir }: { seguir: () => void }) {
  const quienes = useQuienes();
  const { data: clinica } = useDatos();
  if (!quienes || !clinica) return <p className="text-tenue">{t.cargando}</p>;
  const primero = quienes[0];
  return (
    <Tarjeta>
      {primero && <FotoProfesional profesional={primero} />}
      <FormularioProfesional key={primero?.version} profesional={primero} especialidad={clinica.especialidad} alGuardar={seguir} />
    </Tarjeta>
  );
}

function Servicios({ seguir }: { seguir: () => void }) {
  return (
    <Tarjeta>
      <ElegirPlantillas alGuardar={seguir} />
    </Tarjeta>
  );
}

function Horario({ seguir }: { seguir: () => void }) {
  const quienes = useQuienes();
  const [elegido, setElegido] = useState<string | null>(null);
  if (!quienes) return <p className="text-tenue">{t.cargando}</p>;
  const id = elegido ?? quienes[0]?.id;
  if (!id) {
    return (
      <Tarjeta>
        <p>{b.faltaProfesional}</p>
        <Boton asChild>
          <Link href="/panel/bienvenida?paso=3">{t.profesionales.agregar}</Link>
        </Boton>
      </Tarjeta>
    );
  }
  return (
    <Tarjeta>
      {quienes.length > 1 && (
        <Seleccion etiqueta={b.deQuien} value={id} onChange={(e) => setElegido(e.target.value)}>
          {quienes.map((p) => (
            <option key={p.id} value={p.id}>
              {p.nombrePublico}
            </option>
          ))}
        </Seleccion>
      )}
      <EditorHorario key={id} id={id} alGuardar={quienes.length > 1 ? undefined : seguir} />
    </Tarjeta>
  );
}
