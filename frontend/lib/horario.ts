import type { BloqueVista } from "@/lib/api/generado";

/** 1 = lunes … 7 = domingo, igual que en el servidor. */
export const DIAS = [1, 2, 3, 4, 5, 6, 7] as const;

/** Qué día es en la zona indicada, como "2027-03-08". */
export const hoyEn = (zona?: string, ahora = new Date()) => new Intl.DateTimeFormat("en-CA", { timeZone: zona }).format(ahora);

export function sumarDias(dia: string, cuantos: number) {
  const fecha = new Date(`${dia}T00:00:00Z`);
  fecha.setUTCDate(fecha.getUTCDate() + cuantos);
  return fecha.toISOString().slice(0, 10);
}

export const lunesDe = (dia: string) => sumarDias(dia, -((new Date(dia).getUTCDay() + 6) % 7));

/** Deja en los días elegidos lo mismo que en el de origen. */
export function copiarDia(bloques: BloqueVista[], origen: number, destinos: number[]): BloqueVista[] {
  const otros = destinos.filter((d) => d !== origen);
  const modelo = bloques.filter((b) => b.dia === origen);
  return [...bloques.filter((b) => !otros.includes(b.dia)), ...otros.flatMap((dia) => modelo.map((b) => ({ ...b, dia })))];
}

/** Lo que atiende la mayoría de las clínicas, para empezar de algo. */
export function horarioComun(sedeId: string): BloqueVista[] {
  return [1, 2, 3, 4, 5].flatMap((dia) =>
    [
      ["09:00", "13:00"],
      ["15:00", "19:00"],
    ].map(([inicio, fin]) => ({ dia, inicio: inicio!, fin: fin!, sedeId, modalidad: "AMBAS" as const, servicios: [] })),
  );
}
