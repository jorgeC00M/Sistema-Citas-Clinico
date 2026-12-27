package bo.prollajta.citas.profesionales.dominio;

import bo.prollajta.citas.compartido.error.ErrorNegocio;
import java.time.LocalDate;
import java.util.List;

/** Semana de trabajo que vale desde una fecha hasta que empiece la siguiente (PRO-18). */
public record Horario(LocalDate desde, List<Bloque> bloques) {

    private static final List<String> DIAS = List.of("lunes", "martes", "miércoles", "jueves", "viernes", "sábado", "domingo");

    /** @throws ErrorNegocio si hay un bloque mal escrito o dos que se cruzan */
    public void validar(int trasladoMin) {
        for (int i = 0; i < bloques.size(); i++) {
            var b = bloques.get(i);
            if (!b.inicio().isBefore(b.fin())) {
                throw error("El " + describir(b) + ": la hora de salida debe ser después de la de entrada.");
            }
            for (var otro : bloques.subList(0, i)) {
                if (b.choca(otro, trasladoMin)) {
                    throw error("El " + describir(otro) + " se cruza con " + horas(b)
                            + (b.sedeId().equals(otro.sedeId()) ? "." : ". Entre dos sedes hacen falta " + trasladoMin + " minutos."));
                }
            }
        }
    }

    public static ErrorNegocio error(String motivo) {
        return ErrorNegocio.campo("bloques", motivo);
    }

    public static String describir(Bloque b) {
        return DIAS.get(b.dia() - 1) + " " + horas(b);
    }

    private static String horas(Bloque b) {
        return b.inicio() + "–" + b.fin();
    }
}
