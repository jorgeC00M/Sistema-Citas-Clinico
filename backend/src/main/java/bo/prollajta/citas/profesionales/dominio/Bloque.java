package bo.prollajta.citas.profesionales.dominio;

import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

/**
 * Tramo de atención de un día de la semana.
 *
 * @param dia 1 = lunes … 7 = domingo
 * @param servicios vacío = todos los que presta
 */
public record Bloque(UUID sedeId, int dia, LocalTime inicio, LocalTime fin, Modalidad modalidad, List<UUID> servicios) {

    /**
     * Si una persona no puede cumplir los dos: se cruzan, o están en sedes distintas sin tiempo para ir de una a otra
     * (PRO-15).
     */
    public boolean choca(Bloque otro, int trasladoMin) {
        if (dia != otro.dia) {
            return false;
        }
        int descanso = sedeId.equals(otro.sedeId) ? 0 : trasladoMin;
        return minutos(inicio) < minutos(otro.fin) + descanso && minutos(otro.inicio) < minutos(fin) + descanso;
    }

    private static int minutos(LocalTime hora) {
        return hora.toSecondOfDay() / 60;
    }
}
