"use client";

import { useState } from "react";
import { useForm } from "react-hook-form";
import { Aviso } from "@/components/ui/aviso";
import { Area, Campo, Grupo, Opcion, Seleccion } from "@/components/ui/campo";
import { Pie } from "@/components/ui/pie";
import { useAlGuardar } from "@/lib/al-guardar";
import {
  EdicionServicioModalidad,
  type Plantilla,
  type PrestacionVista,
  type ProfesionalVista,
  type ServicioVista,
  useCambiarServicio,
  useCambiarServiciosDeProfesional,
  useCrearDesdePlantillas,
  useCrearServicio,
  useEspecialidades,
  usePlantillas,
  useProfesionales,
  useServicios,
  useServiciosDeProfesional,
} from "@/lib/api/generado";
import { aCentavos, bolivianos, enBolivianos } from "@/lib/formato";
import { campos, erroresDe } from "@/lib/formulario";
import { t } from "@/textos/es";

const s = t.servicios;
const numero = { type: "number", inputMode: "numeric", min: 0 } as const;

const useActivos = () => useProfesionales().data?.profesionales.filter((p) => p.activo);

/** Servicios sugeridos según las especialidades de quienes atienden (PRO-07). */
export function ElegirPlantillas({ alGuardar, cerrar }: { alGuardar: () => void; cerrar?: () => void }) {
  const profesionales = useActivos();
  const plantillas = usePlantillas();
  const servicios = useServicios();
  if (!profesionales || !plantillas.data || !servicios.data) return <p className="text-tenue">{t.cargando}</p>;
  const nombres = servicios.data.filter((x) => x.activo).map((x) => x.nombre.toLowerCase());
  const faltan = plantillas.data.filter((p) => !nombres.includes(p.nombre.toLowerCase()));
  const suyas = profesionales.flatMap((p) => p.especialidades);
  return <Lista {...{ faltan, suyas, profesionales, alGuardar, cerrar }} />;
}

function Lista(p: { faltan: Plantilla[]; suyas: string[]; profesionales: ProfesionalVista[]; alGuardar: () => void; cerrar?: () => void }) {
  const especialidades = useEspecialidades();
  const [todas, setTodas] = useState(!p.faltan.some((x) => p.suyas.includes(x.especialidad)));
  const [elegidas, setElegidas] = useState<number[]>([]);
  const crear = useCrearDesdePlantillas(useAlGuardar(p.alGuardar));
  const visibles = todas ? p.faltan : p.faltan.filter((x) => p.suyas.includes(x.especialidad));
  const grupos = [...new Set(visibles.map((x) => x.especialidad))];
  return (
    <form
      noValidate
      className="space-y-4"
      onSubmit={(e) => {
        e.preventDefault();
        crear.mutate({ data: { plantillas: elegidas, profesionales: p.profesionales.map((x) => x.id) } });
      }}
    >
      {visibles.length === 0 && <Aviso tono="exito">{s.yaTienes}</Aviso>}
      {grupos.map((g) => (
        <Grupo key={g} titulo={especialidades.data?.find((e) => e.codigo === g)?.nombre ?? ""}>
          <div className="grid gap-2 sm:grid-cols-2">
            {visibles
              .filter((x) => x.especialidad === g)
              .map((x) => (
                <Opcion
                  key={x.id}
                  etiqueta={x.nombre}
                  ayuda={`${x.duracionMin} ${t.reglas.minutos}`}
                  checked={elegidas.includes(x.id)}
                  onChange={(e) => setElegidas(e.target.checked ? [...elegidas, x.id] : elegidas.filter((i) => i !== x.id))}
                />
              ))}
          </div>
        </Grupo>
      ))}
      {!todas && (
        <button type="button" className="text-marca-fuerte min-h-11 cursor-pointer underline" onClick={() => setTodas(true)}>
          {s.otrasEspecialidades}
        </button>
      )}
      {erroresDe(crear.error).plantillas && <p className="text-error text-sm">{erroresDe(crear.error).plantillas}</p>}
      <Pie error={crear.error} ocupado={crear.isPending} texto={s.agregarElegidos} cerrar={p.cerrar} />
    </form>
  );
}

/** Crea un servicio o cambia el indicado. */
export function FormularioServicio({ servicio, alGuardar, cerrar }: { servicio?: ServicioVista; alGuardar: () => void; cerrar: () => void }) {
  const profesionales = useActivos();
  const form = useForm({
    defaultValues: {
      nombre: servicio?.nombre ?? "",
      descripcion: servicio?.descripcion ?? "",
      categoria: servicio?.categoria ?? "",
      duracionMin: servicio?.duracionMin ?? 30,
      bufferAntesMin: servicio?.bufferAntesMin ?? 0,
      bufferDespuesMin: servicio?.bufferDespuesMin ?? 0,
      precio: enBolivianos(servicio?.precioCentavos),
      mostrarPrecio: servicio?.mostrarPrecio ?? true,
      modalidad: servicio?.modalidad ?? "PRESENCIAL",
      visibleOnline: servicio?.visibleOnline ?? true,
      aprobacion: servicio?.requiereAprobacion == null ? "" : String(servicio.requiereAprobacion),
      soloPacientesExistentes: servicio?.soloPacientesExistentes ?? false,
      instruccionesPrevias: servicio?.instruccionesPrevias ?? "",
      nombreSensible: servicio?.nombreSensible ?? false,
    },
  });
  const [loPrestan, setLoPrestan] = useState<string[] | null>(null);
  const elegidos = loPrestan ?? profesionales?.map((p) => p.id) ?? [];
  const opciones = useAlGuardar(alGuardar);
  const crear = useCrearServicio(opciones);
  const cambiar = useCambiarServicio(opciones);
  const accion = servicio ? cambiar : crear;
  // Al crear, los datos viajan dentro de "servicio" y sus errores también.
  const errores = Object.fromEntries(Object.entries(erroresDe(accion.error)).map(([k, v]) => [k.replace("servicio.", ""), v]));
  const registrar = campos(form, null);
  const campo = (nombre: Parameters<typeof registrar>[0]) => {
    const deAqui = registrar(nombre);
    return { ...deAqui, error: deAqui.error ?? errores[nombre] };
  };

  const enviar = form.handleSubmit(({ precio, aprobacion, ...d }) => {
    const precioCentavos = aCentavos(precio);
    if (Number.isNaN(precioCentavos)) return form.setError("precio", { message: s.precioInvalido });
    const data = {
      ...d,
      especialidad: servicio?.especialidad ?? null,
      duracionMin: Number(d.duracionMin),
      bufferAntesMin: Number(d.bufferAntesMin),
      bufferDespuesMin: Number(d.bufferDespuesMin),
      precioCentavos,
      requiereAprobacion: aprobacion ? aprobacion === "true" : null,
      version: servicio?.version ?? 1,
    };
    if (servicio) cambiar.mutate({ id: servicio.id, data });
    else crear.mutate({ data: { servicio: data, profesionales: elegidos } });
  });

  return (
    <form noValidate className="space-y-4" onSubmit={enviar}>
      <Campo etiqueta={s.nombre} {...campo("nombre")} />
      <div className="grid items-start gap-4 sm:grid-cols-2">
        <Campo etiqueta={s.duracion} {...numero} {...campo("duracionMin")} />
        <Campo etiqueta={s.precio} ayuda={s.ayudaPrecio} inputMode="decimal" {...campo("precio")} error={campo("precio").error ?? errores.precioCentavos} />
        <Campo etiqueta={s.antes} {...numero} {...campo("bufferAntesMin")} />
        <Campo etiqueta={s.despues} {...numero} {...campo("bufferDespuesMin")} />
        <Seleccion etiqueta={s.modalidad} {...campo("modalidad")}>
          {Object.values(EdicionServicioModalidad).map((m) => (
            <option key={m} value={m}>
              {t.modalidades[m]}
            </option>
          ))}
        </Seleccion>
        <Campo etiqueta={s.categoria} {...campo("categoria")} />
      </div>
      <p className="text-tenue text-sm">{s.ayudaPreparacion}</p>
      <Area etiqueta={s.descripcion} {...campo("descripcion")} />
      <Area etiqueta={s.instrucciones} ayuda={s.ayudaInstrucciones} {...campo("instruccionesPrevias")} />
      {!servicio && profesionales && profesionales.length > 0 && (
        <Grupo titulo={s.quienes}>
          {profesionales.map((p) => (
            <Opcion
              key={p.id}
              etiqueta={p.nombrePublico}
              checked={elegidos.includes(p.id)}
              onChange={(e) => setLoPrestan(e.target.checked ? [...elegidos, p.id] : elegidos.filter((i) => i !== p.id))}
            />
          ))}
        </Grupo>
      )}
      <Grupo titulo={s.online}>
        <Opcion etiqueta={s.visible} ayuda={s.ayudaVisible} {...form.register("visibleOnline")} />
        <Opcion etiqueta={s.mostrarPrecio} {...form.register("mostrarPrecio")} />
        <Opcion etiqueta={s.soloExistentes} {...form.register("soloPacientesExistentes")} />
        <Opcion etiqueta={s.sensible} ayuda={s.ayudaSensible} {...form.register("nombreSensible")} />
      </Grupo>
      <Seleccion etiqueta={s.aprobacion} {...campo("aprobacion")}>
        <option value="">{s.comoLaClinica}</option>
        <option value="true">{s.siempre}</option>
        <option value="false">{s.nunca}</option>
      </Seleccion>
      <Pie error={accion.error} ocupado={accion.isPending} cerrar={cerrar} />
    </form>
  );
}

/** Qué servicios presta un profesional, con su precio y duración si son distintos (PRO-09). */
export function ServiciosDeProfesional({ id, editable }: { id: string; editable: boolean }) {
  const servicios = useServicios();
  const suyos = useServiciosDeProfesional(id);
  if (!servicios.data || !suyos.data) return <p className="text-tenue">{t.cargando}</p>;
  const prestados = suyos.data.servicios;
  const lista = servicios.data.filter((x) => x.activo || prestados.some((p) => p.servicioId === x.id));
  if (lista.length === 0) return <p className="text-tenue">{s.vacio}</p>;
  if (editable) return <Asignar key={JSON.stringify(prestados)} {...{ id, lista, prestados }} />;
  return (
    <ul className="divide-borde divide-y">
      {lista
        .filter((x) => prestados.some((p) => p.servicioId === x.id))
        .map((x) => {
          const p = prestados.find((y) => y.servicioId === x.id);
          return (
            <li key={x.id} className="py-3">
              <p className="font-medium">{x.nombre}</p>
              <p className="text-tenue text-sm">{resumen(p?.duracionMin ?? x.duracionMin, p?.precioCentavos ?? x.precioCentavos)}</p>
            </li>
          );
        })}
    </ul>
  );
}

export const resumen = (minutos: number, precio?: number | null) =>
  `${minutos} ${t.reglas.minutos} · ${precio == null ? s.aConsultar : bolivianos(precio)}`;

type Fila = { presta: boolean; duracion: string; precio: string };

function Asignar({ id, lista, prestados }: { id: string; lista: ServicioVista[]; prestados: PrestacionVista[] }) {
  const [filas, setFilas] = useState<Record<string, Fila>>(() =>
    Object.fromEntries(
      lista.map((x) => {
        const p = prestados.find((y) => y.servicioId === x.id);
        return [x.id, { presta: !!p, duracion: p?.duracionMin ? String(p.duracionMin) : "", precio: enBolivianos(p?.precioCentavos) }];
      }),
    ),
  );
  const [guardado, setGuardado] = useState(false);
  const guardar = useCambiarServiciosDeProfesional(useAlGuardar(() => setGuardado(true)));
  const errores = Object.values(erroresDe(guardar.error));
  const cambiar = (servicio: string, cambio: Partial<Fila>) => {
    setGuardado(false);
    setFilas({ ...filas, [servicio]: { ...filas[servicio]!, ...cambio } });
  };
  const malPrecio = (f: Fila) => f.presta && Number.isNaN(aCentavos(f.precio));
  return (
    <form
      noValidate
      className="space-y-4"
      onSubmit={(e) => {
        e.preventDefault();
        if (Object.values(filas).some(malPrecio)) return;
        const nuevos = Object.entries(filas).filter(([, f]) => f.presta);
        guardar.mutate({
          id,
          data: { servicios: nuevos.map(([servicioId, f]) => ({ servicioId, duracionMin: f.duracion ? Number(f.duracion) : null, precioCentavos: aCentavos(f.precio) })) },
        });
      }}
    >
      <p className="text-tenue text-sm">{s.ayudaPropios}</p>
      {lista.map((x) => {
        const f = filas[x.id]!;
        return (
          <div key={x.id} className="space-y-3">
            <Opcion etiqueta={x.nombre} ayuda={resumen(x.duracionMin, x.precioCentavos)} checked={f.presta} onChange={(e) => cambiar(x.id, { presta: e.target.checked })} />
            {f.presta && (
              <div className="grid grid-cols-2 items-start gap-3 pl-4">
                <Campo etiqueta={s.suDuracion} {...numero} placeholder={String(x.duracionMin)} value={f.duracion} onChange={(e) => cambiar(x.id, { duracion: e.target.value })} />
                <Campo
                  etiqueta={s.suPrecio}
                  inputMode="decimal"
                  placeholder={enBolivianos(x.precioCentavos)}
                  value={f.precio}
                  error={malPrecio(f) ? s.precioInvalido : undefined}
                  onChange={(e) => cambiar(x.id, { precio: e.target.value })}
                />
              </div>
            )}
          </div>
        );
      })}
      {errores[0] && <p className="text-error text-sm">{errores[0]}</p>}
      {guardado && <Aviso tono="exito">{t.guardado}</Aviso>}
      <Pie error={guardar.error} ocupado={guardar.isPending} />
    </form>
  );
}
