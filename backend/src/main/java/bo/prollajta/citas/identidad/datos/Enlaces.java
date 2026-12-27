package bo.prollajta.citas.identidad.datos;

import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Enlaces de un solo uso que se envían por correo a un usuario. De cada uno se guarda solo su hash. */
@Repository
@Transactional(propagation = Propagation.MANDATORY)
public class Enlaces {

    public enum Uso {
        RECUPERAR_PASSWORD("recuperacion_password"),
        VERIFICAR_EMAIL("verificacion_email");

        private final String tabla;

        Uso(String tabla) {
            this.tabla = tabla;
        }
    }

    private final JdbcClient db;

    Enlaces(JdbcClient db) {
        this.db = db;
    }

    /** Crea un enlace y anula los anteriores del mismo usuario. */
    public void crear(Uso uso, byte[] hash, UUID usuarioId, Instant ahora, Instant expira) {
        db.sql("update " + uso.tabla + " set usado_en = ? where usuario_id = ? and usado_en is null")
                .param(ahora.atOffset(ZoneOffset.UTC)).param(usuarioId).update();
        db.sql("insert into " + uso.tabla + " (token_hash, usuario_id, creado_en, expira_en) values (?, ?, ?, ?)")
                .param(hash).param(usuarioId).param(ahora.atOffset(ZoneOffset.UTC)).param(expira.atOffset(ZoneOffset.UTC))
                .update();
    }

    public Optional<UUID> usuarioDe(Uso uso, byte[] hash, Instant ahora) {
        return db.sql("select usuario_id from " + uso.tabla + " where token_hash = ? and usado_en is null and expira_en > ?")
                .param(hash).param(ahora.atOffset(ZoneOffset.UTC))
                .query(UUID.class).optional();
    }

    /** @return falso si otro pedido ya lo usó */
    public boolean usar(Uso uso, byte[] hash, Instant ahora) {
        return db.sql("update " + uso.tabla + " set usado_en = :ahora where token_hash = :hash and usado_en is null and expira_en > :ahora")
                .param("hash", hash).param("ahora", ahora.atOffset(ZoneOffset.UTC))
                .update() == 1;
    }
}
