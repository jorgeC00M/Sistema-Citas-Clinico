package bo.prollajta.citas.identidad.datos;

import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Enlaces para recuperar la contraseña. De cada uno se guarda solo su hash. */
@Repository
@Transactional(propagation = Propagation.MANDATORY)
public class Recuperaciones {

    private final JdbcClient db;

    Recuperaciones(JdbcClient db) {
        this.db = db;
    }

    /** Crea un enlace y anula los anteriores del mismo usuario. */
    public void crear(byte[] hash, UUID usuarioId, Instant ahora, Instant expira) {
        anularDe(usuarioId, ahora);
        db.sql("insert into recuperacion_password (token_hash, usuario_id, creado_en, expira_en) values (?, ?, ?, ?)")
                .param(hash).param(usuarioId).param(ahora.atOffset(ZoneOffset.UTC)).param(expira.atOffset(ZoneOffset.UTC))
                .update();
    }

    public Optional<UUID> usuarioDe(byte[] hash, Instant ahora) {
        return db.sql("select usuario_id from recuperacion_password where token_hash = ? and usado_en is null and expira_en > ?")
                .param(hash).param(ahora.atOffset(ZoneOffset.UTC))
                .query(UUID.class).optional();
    }

    /** @return falso si otro pedido ya lo usó */
    public boolean usar(byte[] hash, Instant ahora) {
        return db.sql("update recuperacion_password set usado_en = :ahora where token_hash = :hash and usado_en is null and expira_en > :ahora")
                .param("hash", hash).param("ahora", ahora.atOffset(ZoneOffset.UTC))
                .update() == 1;
    }

    public void anularDe(UUID usuarioId, Instant ahora) {
        db.sql("update recuperacion_password set usado_en = ? where usuario_id = ? and usado_en is null")
                .param(ahora.atOffset(ZoneOffset.UTC)).param(usuarioId)
                .update();
    }
}
