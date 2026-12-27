/** Fecha corta en la zona indicada; por defecto, la de Bolivia. */
export function fecha(iso: string, zona = "America/La_Paz") {
  return new Intl.DateTimeFormat("es-BO", { day: "2-digit", month: "2-digit", year: "numeric", timeZone: zona }).format(new Date(iso));
}

export function fechaHora(iso: string, zona = "America/La_Paz") {
  const hora = new Intl.DateTimeFormat("es-BO", { hour: "2-digit", minute: "2-digit", hourCycle: "h23", timeZone: zona }).format(new Date(iso));
  return `${fecha(iso, zona)} ${hora}`;
}

/** El dinero viaja en centavos enteros. */
export function bolivianos(centavos: number) {
  const entero = Math.trunc(centavos / 100);
  const resto = centavos % 100;
  return `Bs ${entero.toLocaleString("es-BO", { useGrouping: true })}${resto ? `,${String(resto).padStart(2, "0")}` : ""}`;
}

/** Lee un monto escrito por una persona: "150", "150,5" o "1.250,50". Nulo si está vacío; NaN si no se entiende. */
export function aCentavos(escrito: string): number | null {
  const texto = escrito.trim();
  if (!texto) return null;
  if (!/^(\d+|\d{1,3}(\.\d{3})+)([,.]\d{1,2})?$/.test(texto)) return NaN;
  const [, entero, , , decimales = ""] = /^(\d+|\d{1,3}(\.\d{3})+)([,.](\d{1,2}))?$/.exec(texto)!;
  return Number(entero!.replaceAll(".", "")) * 100 + Number(decimales.padEnd(2, "0"));
}

export const enBolivianos = (centavos: number | null | undefined) =>
  centavos == null ? "" : `${Math.trunc(centavos / 100)}${centavos % 100 ? `,${String(centavos % 100).padStart(2, "0")}` : ""}`;

/** "lunes, 8 de marzo" a partir de "2027-03-08". */
export function diaLargo(dia: string) {
  return new Intl.DateTimeFormat("es-BO", { weekday: "long", day: "numeric", month: "long", timeZone: "UTC" }).format(new Date(dia));
}

/** "08/03/2027" a partir de "2027-03-08". */
export const diaCorto = (dia: string) => fecha(dia, "UTC");
