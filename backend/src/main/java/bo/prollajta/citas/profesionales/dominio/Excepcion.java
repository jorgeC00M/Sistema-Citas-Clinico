package bo.prollajta.citas.profesionales.dominio;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

/**
 * Cambio puntual del horario (PRO-16).
 *
 * @param profesionalId nulo = para todos los de la sede
 * @param sedeId nulo = en todas las sedes
 */
public record Excepcion(UUID id, UUID profesionalId, UUID sedeId, Tipo tipo, Instant inicio, Instant fin, String motivo) {

    public enum Tipo { BLOQUEO, HORARIO_EXTRA }

    public LocalDateTime inicioEn(ZoneId zona) {
        return LocalDateTime.ofInstant(inicio, zona);
    }

    public LocalDateTime finEn(ZoneId zona) {
        return LocalDateTime.ofInstant(fin, zona);
    }

    /** Un horario extra empieza y termina el mismo día. */
    public Bloque comoBloque(ZoneId zona) {
        var desde = inicioEn(zona);
        return new Bloque(sedeId, desde.getDayOfWeek().getValue(), desde.toLocalTime(), finEn(zona).toLocalTime(),
                Modalidad.AMBAS, List.of());
    }
}
