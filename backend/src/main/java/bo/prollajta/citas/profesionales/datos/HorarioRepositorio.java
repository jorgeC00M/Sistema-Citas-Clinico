package bo.prollajta.citas.profesionales.datos;

import bo.prollajta.citas.compartido.Ids;
import bo.prollajta.citas.compartido.contexto.ContextoOrganizacion;
import bo.prollajta.citas.profesionales.dominio.Bloque;
import bo.prollajta.citas.profesionales.dominio.Excepcion;
import bo.prollajta.citas.profesionales.dominio.Feriado;
import bo.prollajta.citas.profesionales.dominio.Horario;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Horarios semanales, excepciones y feriados. */
@Repository
@Transactional(propagation = Propagation.MANDATORY)
public class HorarioRepositorio {

    private final JdbcClient db;

    HorarioRepositorio(JdbcClient db) {
        this.db = db;
    }

    /** El que está vigente en esa fecha y los que vienen después, en orden. */
    public List<Horario> desde(UUID profesionalId, LocalDate fecha) {
        record Version(UUID id, LocalDate desde) {}
        return db.sql("""
                        select id, desde from horario where organizacion_id = ctx_organizacion() and profesional_id = :profesional
                          and desde >= coalesce((select max(desde) from horario where organizacion_id = ctx_organizacion()
                            and profesional_id = :profesional and desde <= :fecha), :fecha)
                        order by desde
                        """)
                .param("profesional", profesionalId).param("fecha", fecha).query(Version.class).list().stream()
                .map(v -> new Horario(v.desde(), bloques(v.id()))).toList();
    }

    private List<Bloque> bloques(UUID horarioId) {
        return db.sql("""
                        select sede_id, dia, inicio, fin, modalidad, array_to_string(servicios, ',') as servicios from horario_bloque
                        where organizacion_id = ctx_organizacion() and horario_id = ? order by dia, inicio
                        """)
                .param(horarioId).query(Bloque.class).list();
    }

    /** Reemplaza el que empezaba ese mismo día. Los demás no cambian. */
    public void guardar(UUID profesionalId, Horario h) {
        borrar(profesionalId, h.desde());
        UUID id = Ids.nuevo();
        db.sql("insert into horario (id, organizacion_id, profesional_id, desde) values (?, ctx_organizacion(), ?, ?)")
                .params(id, profesionalId, h.desde()).update();
        for (var b : h.bloques()) {
            db.sql("""
                            insert into horario_bloque (id, organizacion_id, horario_id, sede_id, dia, inicio, fin, modalidad, servicios)
                            values (?, ctx_organizacion(), ?, ?, ?, ?, ?, ?, string_to_array(?, ',')::uuid[])
                            """)
                    .params(Ids.nuevo(), id, b.sedeId(), b.dia(), b.inicio(), b.fin(), b.modalidad().name(),
                            String.join(",", b.servicios().stream().map(UUID::toString).toList())).update();
        }
    }

    public boolean borrar(UUID profesionalId, LocalDate desde) {
        return db.sql("delete from horario where organizacion_id = ctx_organizacion() and profesional_id = ? and desde = ?")
                .params(profesionalId, desde).update() > 0;
    }

    /** Si algún horario vigente o futuro usa esa sede. */
    public boolean usaSede(UUID sedeId, LocalDate hoy) {
        return db.sql("""
                        select exists (select 1 from horario_bloque b join horario h on h.id = b.horario_id
                          join profesional p on p.id = h.profesional_id
                          where b.organizacion_id = ctx_organizacion() and b.sede_id = :sede and p.activo
                            and not exists (select 1 from horario s where s.profesional_id = h.profesional_id
                              and s.desde > h.desde and s.desde <= :hoy))
                        """)
                .param("sede", sedeId).param("hoy", hoy).query(Boolean.class).single();
    }

    public boolean hayAlguno() {
        return db.sql("select exists (select 1 from horario_bloque where organizacion_id = ctx_organizacion())").query(Boolean.class).single();
    }

    // -------------------------------------------------------------- excepciones

    /** Las suyas y las de toda la clínica o su sede. Con {@code profesionalId} nulo, solo estas últimas. */
    public List<Excepcion> excepciones(UUID profesionalId, Instant desde, Instant hasta) {
        return db.sql("""
                        select id, profesional_id, sede_id, tipo, inicio, fin, motivo from excepcion_horario
                        where organizacion_id = ctx_organizacion() and (profesional_id is null or profesional_id = :profesional::uuid)
                          and fin > :desde and (:hasta::timestamptz is null or inicio < :hasta::timestamptz) order by inicio
                        """)
                .param("profesional", profesionalId).param("desde", desde.atOffset(ZoneOffset.UTC))
                .param("hasta", hasta == null ? null : hasta.atOffset(ZoneOffset.UTC)).query(Excepcion.class).list();
    }

    public void crear(Excepcion e) {
        db.sql("""
                        insert into excepcion_horario (id, organizacion_id, profesional_id, sede_id, tipo, inicio, fin, motivo, creado_por)
                        values (?, ctx_organizacion(), ?::uuid, ?::uuid, ?, ?, ?, ?, ?::uuid)
                        """)
                .params(e.id(), e.profesionalId(), e.sedeId(), e.tipo().name(), e.inicio().atOffset(ZoneOffset.UTC),
                        e.fin().atOffset(ZoneOffset.UTC), e.motivo(), ContextoOrganizacion.actual().usuarioId()).update();
    }

    /** Solo si es de ese profesional y no terminó; con nulo, solo si es de toda la clínica. */
    public boolean borrarExcepcion(UUID profesionalId, UUID id, Instant ahora) {
        return db.sql("""
                        delete from excepcion_horario where organizacion_id = ctx_organizacion() and id = ?
                          and profesional_id is not distinct from ?::uuid and fin > ?
                        """)
                .params(id, profesionalId, ahora.atOffset(ZoneOffset.UTC)).update() > 0;
    }

    // ----------------------------------------------------------------- feriados

    public List<Feriado> feriados(LocalDate desde, LocalDate hasta) {
        return db.sql("""
                        select f.id, f.fecha, f.nombre, f.departamento, t.feriado_id is not null as atiende
                        from feriado f left join feriado_trabajado t on t.feriado_id = f.id and t.organizacion_id = ctx_organizacion()
                        where f.fecha between ? and ? order by f.fecha, f.id
                        """)
                .params(desde, hasta).query(Feriado.class).list();
    }

    public boolean existeFeriado(int id) {
        return db.sql("select exists (select 1 from feriado where id = ?)").param(id).query(Boolean.class).single();
    }

    public void atender(int feriadoId, boolean atiende) {
        db.sql(atiende
                        ? "insert into feriado_trabajado (organizacion_id, feriado_id) values (ctx_organizacion(), ?) on conflict do nothing"
                        : "delete from feriado_trabajado where organizacion_id = ctx_organizacion() and feriado_id = ?")
                .param(feriadoId).update();
    }
}
