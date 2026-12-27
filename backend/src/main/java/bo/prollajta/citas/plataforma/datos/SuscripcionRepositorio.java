package bo.prollajta.citas.plataforma.datos;

import bo.prollajta.citas.compartido.error.ErrorNegocio;
import bo.prollajta.citas.plataforma.dominio.Pago;
import bo.prollajta.citas.plataforma.dominio.Plan;
import bo.prollajta.citas.plataforma.dominio.Suscripcion;
import bo.prollajta.citas.plataforma.dominio.Uso;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Planes, suscripciones y sus pagos. Todo cambio bloquea primero la suscripción, también los de un pago. */
@Repository
@Transactional
public class SuscripcionRepositorio {

    private final JdbcClient db;

    SuscripcionRepositorio(JdbcClient db) {
        this.db = db;
    }

    public Suscripcion leer(UUID organizacionId) {
        return buscar(organizacionId, "");
    }

    public Suscripcion bloquear(UUID organizacionId) {
        return buscar(organizacionId, " for update");
    }

    private Suscripcion buscar(UUID organizacionId, String modo) {
        return db.sql("select * from suscripcion where organizacion_id = ?" + modo).param(organizacionId)
                .query(Suscripcion.class).optional().orElseThrow(ErrorNegocio::noEncontrado);
    }

    public void guardar(Suscripcion s) {
        db.sql("""
                        insert into suscripcion (organizacion_id, plan, periodo, estado, inicio, fin, gracia_hasta, ultimo_aviso)
                        values (:id, :plan, :periodo, :estado, :inicio, :fin, :gracia, :aviso)
                        on conflict (organizacion_id) do update set plan = :plan, periodo = :periodo, estado = :estado,
                          inicio = :inicio, fin = :fin, gracia_hasta = :gracia, ultimo_aviso = :aviso
                        """)
                .param("id", s.organizacionId()).param("plan", s.plan())
                .param("periodo", s.periodo() == null ? null : s.periodo().name())
                .param("estado", s.estado().name()).param("inicio", utc(s.inicio())).param("fin", utc(s.fin()))
                .param("gracia", utc(s.graciaHasta())).param("aviso", s.ultimoAviso()).update();
    }

    public List<UUID> porRevisar(Instant ahora) {
        return db.sql("select suscripciones_por_revisar(?)").param(utc(ahora)).query(UUID.class).list();
    }

    public List<Plan> planes() {
        return db.sql("""
                select p.*, (select string_agg(funcion, ',' order by funcion) from plan_funcion f where f.plan = p.codigo) as funciones
                from plan p order by orden""").query(Plan.class).list();
    }

    public Plan plan(String codigo) {
        return planes().stream().filter(p -> p.codigo().equals(codigo)).findFirst()
                .orElseThrow(() -> ErrorNegocio.campo("plan", "Elige un plan."));
    }

    public Uso uso(UUID organizacionId, LocalDate mes) {
        return db.sql("select citas_creadas, whatsapp_enviados from uso_mensual where organizacion_id = ? and mes = ?")
                .params(organizacionId, mes).query(Uso.class).optional().orElse(new Uso(0, 0));
    }

    // ------------------------------------------------------------------ pagos

    public List<Pago> pagos(UUID organizacionId) {
        return db.sql("select * from pago_suscripcion where organizacion_id = ? order by creado_en desc limit 24")
                .param(organizacionId).query(Pago.class).list();
    }

    public Pago pago(UUID organizacionId, UUID pagoId) {
        return db.sql("select * from pago_suscripcion where organizacion_id = ? and id = ?")
                .params(organizacionId, pagoId).query(Pago.class).optional().orElseThrow(ErrorNegocio::noEncontrado);
    }

    public Optional<Pago> enRevision(UUID organizacionId) {
        return db.sql("select * from pago_suscripcion where organizacion_id = ? and estado = 'PENDIENTE'")
                .param(organizacionId).query(Pago.class).optional();
    }

    public void crearPago(UUID organizacionId, Pago p) {
        db.sql("""
                        insert into pago_suscripcion (id, organizacion_id, plan, periodo, monto_centavos, metodo, referencia,
                          comprobante_id, creado_en) values (?, ?, ?, ?, ?, ?, ?, ?, ?)
                        """)
                .params(p.id(), organizacionId, p.plan(), p.periodo().name(), p.montoCentavos(), p.metodo().name(),
                        p.referencia(), p.comprobanteId(), utc(p.creadoEn())).update();
    }

    public void resolverPago(UUID organizacionId, UUID pagoId, Pago.Estado estado, String motivo, UUID quien, Instant ahora) {
        db.sql("""
                        update pago_suscripcion set estado = ?, motivo_rechazo = ?, resuelto_por = ?, resuelto_en = ?
                        where organizacion_id = ? and id = ?
                        """)
                .params(estado.name(), motivo, quien, utc(ahora), organizacionId, pagoId).update();
    }

    public void marcarAlertado(UUID organizacionId, UUID pagoId, Instant ahora) {
        db.sql("update pago_suscripcion set alertado_en = ? where organizacion_id = ? and id = ?")
                .params(utc(ahora), organizacionId, pagoId).update();
    }

    private static OffsetDateTime utc(Instant instante) {
        return instante == null ? null : instante.atOffset(ZoneOffset.UTC);
    }
}
