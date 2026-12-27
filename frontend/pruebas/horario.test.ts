import { expect, test } from "vitest";
import { aCentavos, enBolivianos } from "@/lib/formato";
import { copiarDia, horarioComun, hoyEn, lunesDe, sumarDias } from "@/lib/horario";

test("copiar un día reemplaza los elegidos y no toca los demás", () => {
  const base = horarioComun("s").filter((b) => b.dia <= 2);
  const sinTarde = base.filter((b) => b.dia !== 1 || b.inicio === "09:00");
  const copiado = copiarDia(sinTarde, 1, [1, 6]);
  expect(copiado.filter((b) => b.dia === 6)).toEqual([{ ...sinTarde[0], dia: 6 }]);
  expect(copiado.filter((b) => b.dia === 1)).toHaveLength(1);
  expect(copiado.filter((b) => b.dia === 2)).toHaveLength(2);
});

test("la semana empieza en lunes y hoy depende de la zona de la clínica", () => {
  expect(lunesDe("2027-03-14")).toBe("2027-03-08");
  expect(lunesDe("2027-03-08")).toBe("2027-03-08");
  expect(sumarDias("2027-02-28", 1)).toBe("2027-03-01");
  expect(hoyEn("America/La_Paz", new Date("2027-03-08T03:00:00Z"))).toBe("2027-03-07");
});

test("lee montos como se escriben", () => {
  expect(aCentavos("150")).toBe(15000);
  expect(aCentavos("150,5")).toBe(15050);
  expect(aCentavos("1.250,50")).toBe(125050);
  expect(aCentavos("0.29")).toBe(29);
  expect(aCentavos(" ")).toBeNull();
  expect(aCentavos("150 Bs")).toBeNaN();
  expect(aCentavos("1.25,3")).toBeNaN();
  expect(enBolivianos(15050)).toBe("150,50");
});
