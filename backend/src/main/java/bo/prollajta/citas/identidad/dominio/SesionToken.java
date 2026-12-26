package bo.prollajta.citas.identidad.dominio;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Transient;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.domain.Persistable;

/** Un refresh token. Se guarda solo su hash: con una copia de la base no se puede entrar. */
@Entity
public class SesionToken implements Persistable<byte[]> {

    /** Margen para dos pestañas que renuevan a la vez o una respuesta que se perdió. */
    public static final Duration TOLERANCIA = Duration.ofSeconds(30);

    @Id
    private byte[] tokenHash;

    private UUID sesionId;
    private Instant creadoEn;
    private Instant rotadoEn;

    @Transient
    private boolean nuevo = true;

    protected SesionToken() {}

    public SesionToken(byte[] tokenHash, UUID sesionId, Instant ahora) {
        this.tokenHash = tokenHash;
        this.sesionId = sesionId;
        this.creadoEn = ahora;
    }

    public boolean reutilizado(Instant ahora) {
        return rotadoEn != null && rotadoEn.plus(TOLERANCIA).isBefore(ahora);
    }

    public void rotar(Instant ahora) {
        if (rotadoEn == null) {
            rotadoEn = ahora;
        }
    }

    @Override public byte[] getId() { return tokenHash; }
    @Override public boolean isNew() { return nuevo; }

    @PostLoad
    @PostPersist
    void marcarGuardado() { nuevo = false; }
}
