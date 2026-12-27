package bo.prollajta.citas.identidad.dominio;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** @param profesionalId perfil que recibirá quien la acepte; nulo si no atiende */
public record Invitacion(UUID id, String email, List<Rol> roles, UUID profesionalId, Instant expiraEn) {

    public static final Duration VIGENCIA = Duration.ofDays(7);

    public boolean vigente(Instant ahora) {
        return expiraEn.isAfter(ahora);
    }
}
