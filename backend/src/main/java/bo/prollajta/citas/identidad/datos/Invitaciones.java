package bo.prollajta.citas.identidad.datos;

import bo.prollajta.citas.identidad.dominio.Invitacion;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Repository
@Transactional(propagation = Propagation.MANDATORY)
public class Invitaciones {

    private static final String ABIERTAS = """
            select id, email::text as email, array_to_string(roles, ',') as roles, profesional_id, expira_en from invitacion
            where organizacion_id = ctx_organizacion() and aceptada_en is null and anulada_en is null""";

    private final JdbcClient db;

    Invitaciones(JdbcClient db) {
        this.db = db;
    }

    /** El enlace llega sin clínica: la base responde solo de cuál es. */
    public Optional<UUID> clinicaDe(byte[] hash) {
        // Sin filas la función devuelve un nulo, que Optional no admite como valor.
        return db.sql("select o from invitacion_organizacion(?) o where o is not null").param(hash).query(UUID.class).optional();
    }

    public List<Invitacion> abiertas() {
        return db.sql(ABIERTAS + " order by creado_en").query(Invitacion.class).list();
    }

    public Optional<Invitacion> abiertaPorHash(byte[] hash) {
        return db.sql(ABIERTAS + " and token_hash = ? for update").param(hash).query(Invitacion.class).optional();
    }

    public void crear(Invitacion i, byte[] hash, UUID invitadoPor, Instant ahora) {
        db.sql("""
                        insert into invitacion (id, organizacion_id, email, roles, profesional_id, token_hash, invitado_por, creado_en, expira_en)
                        values (?, ctx_organizacion(), ?::citext, string_to_array(?, ','), ?, ?, ?, ?, ?)
                        """)
                .params(i.id(), i.email(), String.join(",", i.roles().stream().map(Enum::name).toList()), i.profesionalId(), hash, invitadoPor,
                        utc(ahora), utc(i.expiraEn())).update();
    }

    /** El enlace anterior deja de servir. */
    public void renovar(UUID id, byte[] hash, Instant expira) {
        db.sql("update invitacion set token_hash = ?, expira_en = ? where id = ? and organizacion_id = ctx_organizacion()")
                .params(hash, utc(expira), id).update();
    }

    public void anular(UUID id, Instant ahora) {
        cerrar("anulada_en", id, ahora);
    }

    public void aceptar(UUID id, Instant ahora) {
        cerrar("aceptada_en", id, ahora);
    }

    private void cerrar(String columna, UUID id, Instant ahora) {
        db.sql("update invitacion set " + columna + " = ? where id = ? and organizacion_id = ctx_organizacion()")
                .params(utc(ahora), id).update();
    }

    private static OffsetDateTime utc(Instant instante) {
        return instante.atOffset(ZoneOffset.UTC);
    }
}
