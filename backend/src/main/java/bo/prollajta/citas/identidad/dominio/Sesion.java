package bo.prollajta.citas.identidad.dominio;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import java.net.InetAddress;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.UuidGenerator;

/** Un dispositivo donde entró el usuario. Agrupa todos los refresh token que se van rotando (USR-02). */
@Entity
public class Sesion {

    public static final Duration DURACION = Duration.ofDays(30);
    public static final Duration INACTIVIDAD = Duration.ofHours(12);

    public enum Motivo { SALIDA, TOKEN_REUTILIZADO, CAMBIO_PASSWORD }

    @Id
    @GeneratedValue
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    private UUID usuarioId;
    private UUID organizacionActivaId;
    private InetAddress ip;
    private String userAgent;
    private Instant creadoEn;
    private Instant ultimoUsoEn;
    private Instant expiraEn;
    private Instant revocadoEn;
    private String motivoRevocacion;

    protected Sesion() {}

    public Sesion(UUID usuarioId, UUID organizacionActivaId, String ip, String userAgent, Instant ahora) {
        this.usuarioId = usuarioId;
        this.organizacionActivaId = organizacionActivaId;
        this.ip = ip == null ? null : InetAddress.ofLiteral(ip);
        this.userAgent = userAgent;
        this.creadoEn = ahora;
        this.ultimoUsoEn = ahora;
        this.expiraEn = ahora.plus(DURACION);
    }

    public boolean vigente(Instant ahora) {
        return revocadoEn == null && expiraEn.isAfter(ahora) && ultimoUsoEn.plus(INACTIVIDAD).isAfter(ahora);
    }

    public void usar(Instant ahora) {
        ultimoUsoEn = ahora;
    }

    public void elegir(UUID organizacionId) {
        organizacionActivaId = organizacionId;
    }

    public void revocar(Motivo motivo, Instant ahora) {
        if (revocadoEn == null) {
            revocadoEn = ahora;
            motivoRevocacion = motivo.name();
        }
    }

    public UUID id() { return id; }
    public UUID usuarioId() { return usuarioId; }
    public UUID organizacionActivaId() { return organizacionActivaId; }
}
