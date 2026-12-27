import { expect, test } from "vitest";
import { bolivianos, fecha, fechaHora } from "@/lib/formato";

test("muestra los centavos solo si hay", () => {
  expect(bolivianos(35000)).toBe("Bs 350");
  expect(bolivianos(35005)).toBe("Bs 350,05");
  expect(bolivianos(1234500)).toMatch(/^Bs 12.345$/);
});

test("las fechas van en la zona de la clínica, no en la del aparato", () => {
  expect(fecha("2027-03-08T02:00:00Z")).toBe("07/03/2027");
  expect(fechaHora("2027-03-08T18:05:00Z", "America/La_Paz")).toBe("08/03/2027 14:05");
});
