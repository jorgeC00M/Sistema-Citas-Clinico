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
