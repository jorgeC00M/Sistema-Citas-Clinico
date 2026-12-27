"use client";

import { Copy, Plus, Trash2 } from "lucide-react";
import { useState } from "react";
import { Aviso, AvisoError } from "@/components/ui/aviso";
import { Boton } from "@/components/ui/boton";
import { Campo, Grupo, Opcion, Seleccion } from "@/components/ui/campo";
import { Dialogo } from "@/components/ui/dialogo";
import { ErrorGeneral } from "@/components/ui/pie";
import { useAlGuardar } from "@/lib/al-guardar";
import {
  type BloqueVista,
  BloqueVistaModalidad,
  type HorarioVista,
  type SedeVista,
  type ServicioVista,
  useCambiarHorarioSemanal,
  useDescartarHorario,
  useHorarioSemanal,
  useSedes,
  useServicios,
} from "@/lib/api/generado";
import { diaCorto } from "@/lib/formato";
import { erroresDe } from "@/lib/formulario";
import { copiarDia, DIAS, horarioComun } from "@/lib/horario";
import { t } from "@/textos/es";

const h = t.horarios;

/** Horario semanal de un profesional: varios bloques por día, por sede y desde la fecha que se elija (PRO-13 a PRO-18). */
export function EditorHorario({ id, alGuardar }: { id: string; alGuardar?: () => void }) {
  const { data, error } = useHorarioSemanal(id);
  const sedes = useSedes();
  const servicios = useServicios();
  const [elegido, setElegido] = useState<string | null>(null);
  const [guardado, setGuardado] = useState(false);
  const descartar = useDescartarHorario(useAlGuardar(() => setElegido(null)));
  if (error) return <AvisoError>{error.message}</AvisoError>;
  if (!data || !sedes.data || !servicios.data) return <p className="text-tenue">{t.cargando}</p>;

  const actual = data.horarios.find((v) => v.desde === elegido) ?? data.horarios[0];
  const futuro = !!actual && actual.desde > data.hoy;
  return (
    <div className="space-y-4">
      {(data.horarios.length > 1 || futuro) && (
        <div className="flex flex-wrap items-end gap-3">
          <div className="min-w-0 flex-1 basis-56">
            <Seleccion etiqueta={h.cual} value={actual?.desde} onChange={(e) => setElegido(e.target.value)}>
              {data.horarios.map((v) => (
                <option key={v.desde} value={v.desde}>
                  {v.desde > data.hoy ? `${h.desdeEl} ${diaCorto(v.desde)}` : h.elDeAhora}
                </option>
              ))}
            </Seleccion>
          </div>
          {futuro && (
            <Boton type="button" tipo="peligro" disabled={descartar.isPending} onClick={() => descartar.mutate({ id, desde: actual.desde })}>
              {h.descartar}
            </Boton>
          )}
        </div>
      )}
      <ErrorGeneral error={descartar.error} />
      <Editor
        key={`${data.version}-${actual?.desde}`}
        id={id}
        hoy={data.hoy}
        version={data.version}
        horario={actual}
        sedes={sedes.data.filter((s) => s.activa)}
        servicios={servicios.data.filter((s) => s.activo && s.profesionales.includes(id))}
        alCambiar={() => setGuardado(false)}
        alGuardar={(desde) => {
          setElegido(desde);
          setGuardado(true);
          alGuardar?.();
        }}
      />
      {guardado && <Aviso tono="exito">{t.guardado}</Aviso>}
    </div>
  );
}

type PropsEditor = {
  id: string;
  hoy: string;
  version: number;
  horario?: HorarioVista;
  sedes: SedeVista[];
  servicios: ServicioVista[];
  alCambiar: () => void;
  alGuardar: (desde: string) => void;
};

function Editor({ id, hoy, version, horario, sedes, servicios, alCambiar, alGuardar }: PropsEditor) {
  const [bloques, setBloques] = useState<BloqueVista[]>(horario?.bloques ?? []);
  const [desde, setDesde] = useState(horario && horario.desde > hoy ? horario.desde : hoy);
  const [copiando, setCopiando] = useState<number | null>(null);
  const guardar = useCambiarHorarioSemanal(useAlGuardar(() => alGuardar(desde)));
  const errores = erroresDe(guardar.error);
  const sede = sedes[0]!.id;
  const cambiar = (nuevos: BloqueVista[]) => {
    alCambiar();
    setBloques(nuevos);
  };

  return (
    <form
      noValidate
      className="space-y-4"
      onSubmit={(e) => {
        e.preventDefault();
        guardar.mutate({ id, data: { desde, bloques, version } });
      }}
    >
      {bloques.length === 0 && (
        <div className="bg-fondo space-y-3 rounded-lg p-4">
          <p>{h.vacio}</p>
          <Boton type="button" tipo="secundario" onClick={() => cambiar(horarioComun(sede))}>
            {h.usarComun}
          </Boton>
        </div>
      )}
      <ul className="divide-borde divide-y">
        {DIAS.map((dia) => {
          const delDia = bloques.map((b, i) => ({ b, i })).filter(({ b }) => b.dia === dia);
          return (
            <li key={dia} className="grid grid-cols-1 gap-3 py-4 sm:grid-cols-[7rem_1fr]">
              <h3 className="font-medium sm:pt-2.5">{h.dias[dia]}</h3>
              <div className="space-y-3">
                {delDia.length === 0 && <p className="text-tenue sm:pt-2.5">{h.noAtiende}</p>}
                {delDia.map(({ b, i }, n) => (
                  <Bloque
                    key={i}
                    nombre={`${h.dias[dia]} ${n + 1}`}
                    bloque={b}
                    sedes={sedes}
                    servicios={servicios}
                    alCambiar={(nuevo) => cambiar(bloques.with(i, nuevo))}
                    alQuitar={() => cambiar(bloques.toSpliced(i, 1))}
                  />
                ))}
                <div className="flex flex-wrap gap-2">
                  <Boton
                    type="button"
                    tipo="secundario"
                    aria-label={`${h.agregar}: ${h.dias[dia]}`}
                    onClick={() => cambiar([...bloques, siguiente(dia, delDia.at(-1)?.b, sede)])}
                  >
                    <Plus aria-hidden className="size-5" />
                    {h.agregar}
                  </Boton>
                  {delDia.length > 0 && (
                    <Boton type="button" tipo="secundario" aria-label={`${h.copiar}: ${h.dias[dia]}`} onClick={() => setCopiando(dia)}>
                      <Copy aria-hidden className="size-5" />
                      {h.copiar}
                    </Boton>
                  )}
                </div>
              </div>
            </li>
          );
        })}
      </ul>
      <Campo
        etiqueta={h.desde}
        type="date"
        min={hoy}
        value={desde}
        ayuda={h.ayudaDesde}
        error={errores.desde}
        className="sm:max-w-56"
        onChange={(e) => {
          alCambiar();
          setDesde(e.target.value);
        }}
      />
      <ErrorGeneral error={guardar.error} />
      {Object.entries(errores)
        .filter(([campo]) => campo !== "desde")
        .slice(0, 1)
        .map(([campo, texto]) => (
          <AvisoError key={campo}>{texto}</AvisoError>
        ))}
      <Boton type="submit" disabled={guardar.isPending || !desde}>
        {guardar.isPending ? t.guardando : desde > hoy ? `${h.guardarDesde} ${diaCorto(desde)}` : h.guardar}
      </Boton>
      {copiando && (
        <Copiar
          dia={copiando}
          cerrar={() => setCopiando(null)}
          alCopiar={(dias) => {
            cambiar(copiarDia(bloques, copiando, dias));
            setCopiando(null);
          }}
        />
      )}
    </form>
  );
}

/** El primero del día, por la mañana; el segundo, por la tarde. */
function siguiente(dia: number, anterior: BloqueVista | undefined, sedeId: string): BloqueVista {
  const base = anterior ?? { sedeId, modalidad: "AMBAS" as const, servicios: [] };
  const [inicio, fin] = !anterior ? ["09:00", "13:00"] : anterior.fin <= "15:00" ? ["15:00", "19:00"] : ["", ""];
  return { ...base, dia, inicio, fin };
}

type PropsBloque = {
  nombre: string;
  bloque: BloqueVista;
  sedes: SedeVista[];
  servicios: ServicioVista[];
  alCambiar: (b: BloqueVista) => void;
  alQuitar: () => void;
};

function Bloque({ nombre, bloque: b, sedes, servicios, alCambiar, alQuitar }: PropsBloque) {
  const limitado = b.modalidad !== "AMBAS" || b.servicios.length > 0;
  const hora = "border-borde min-h-11 min-w-0 flex-1 rounded-lg border bg-white px-2 text-base max-sm:[&::-webkit-calendar-picker-indicator]:hidden sm:w-32 sm:flex-none";
  return (
    <div className="space-y-2">
      <div className="flex items-center gap-2">
        <input type="time" aria-label={`${nombre}: ${h.entrada}`} className={hora} value={b.inicio} onChange={(e) => alCambiar({ ...b, inicio: e.target.value })} />
        <span aria-hidden>–</span>
        <input type="time" aria-label={`${nombre}: ${h.salida}`} className={hora} value={b.fin} onChange={(e) => alCambiar({ ...b, fin: e.target.value })} />
        <button type="button" aria-label={`${t.quitar}: ${nombre}`} className="text-error hover:bg-error-suave grid size-11 shrink-0 cursor-pointer place-items-center rounded-lg" onClick={alQuitar}>
          <Trash2 aria-hidden className="size-5" />
        </button>
      </div>
      {sedes.length > 1 && (
        <select aria-label={`${nombre}: ${h.sede}`} className="border-borde min-h-11 max-w-full rounded-lg border bg-white px-3" value={b.sedeId} onChange={(e) => alCambiar({ ...b, sedeId: e.target.value })}>
          {sedes.map((s) => (
            <option key={s.id} value={s.id}>
              {s.nombre}
            </option>
          ))}
        </select>
      )}
      <details open={limitado || undefined} className="text-sm">
        <summary className="text-marca-fuerte inline-block min-h-8 cursor-pointer py-1">{h.limitar}</summary>
        <div className="mt-2 max-w-md space-y-3">
          <Seleccion etiqueta={t.servicios.modalidad} value={b.modalidad} onChange={(e) => alCambiar({ ...b, modalidad: e.target.value as BloqueVista["modalidad"] })}>
            {Object.values(BloqueVistaModalidad).map((m) => (
              <option key={m} value={m}>
                {t.modalidades[m]}
              </option>
            ))}
          </Seleccion>
          {servicios.length > 0 && (
            <Grupo titulo={h.soloServicios}>
              {servicios.map((s) => (
                <Opcion
                  key={s.id}
                  etiqueta={s.nombre}
                  checked={b.servicios.includes(s.id)}
                  onChange={(e) => alCambiar({ ...b, servicios: e.target.checked ? [...b.servicios, s.id] : b.servicios.filter((x) => x !== s.id) })}
                />
              ))}
              <p className="text-tenue">{h.ayudaServicios}</p>
            </Grupo>
          )}
        </div>
      </details>
    </div>
  );
}

function Copiar({ dia, cerrar, alCopiar }: { dia: number; cerrar: () => void; alCopiar: (dias: number[]) => void }) {
  const [dias, setDias] = useState<number[]>([1, 2, 3, 4, 5].filter((d) => d !== dia));
  return (
    <Dialogo titulo={`${h.copiarEl} ${h.dias[dia as 1].toLowerCase()} ${h.a}`} alCerrar={cerrar}>
      <Grupo titulo={h.reemplaza}>
        {DIAS.filter((d) => d !== dia).map((d) => (
          <Opcion key={d} etiqueta={h.dias[d]} checked={dias.includes(d)} onChange={(e) => setDias(e.target.checked ? [...dias, d] : dias.filter((x) => x !== d))} />
        ))}
      </Grupo>
      <div className="flex flex-wrap justify-end gap-3">
        <Boton type="button" tipo="secundario" onClick={cerrar}>
          {t.cancelar}
        </Boton>
        <Boton type="button" disabled={dias.length === 0} onClick={() => alCopiar(dias)}>
          {h.copiar}
        </Boton>
      </div>
    </Dialogo>
  );
}

