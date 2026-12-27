package bo.prollajta.citas.plataforma.datos;

import bo.prollajta.citas.compartido.error.ErrorNegocio;
import bo.prollajta.citas.plataforma.Organizaciones.Resumen;
import bo.prollajta.citas.plataforma.dominio.Clinica;
import bo.prollajta.citas.plataforma.dominio.Clinica.Perfil;
import bo.prollajta.citas.plataforma.dominio.Reglas;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
@Transactional
public class ClinicaRepositorio {

    private static final String COLUMNAS = """
            id, nombre, slug::text as slug, tipo, perfil, especialidad, ciudad, telefono, email, nit, razon_social,
            array_to_string(modulos, ',') as modulos, logo_id, zona_horaria, estado, motivo_suspension,
            slug_cambiado_en, datos_completados_en, creado_en, version""";

    private final JdbcClient db;

    ClinicaRepositorio(JdbcClient db) {
        this.db = db;
    }

    public List<Resumen> resumenes(Collection<UUID> ids) {
        return ids.isEmpty() ? List.of()
                : db.sql("select id, nombre, slug::text as slug, zona_horaria from organizacion where id in (:ids) order by nombre")
                        .param("ids", ids).query(Resumen.class).list();
    }

    public Clinica leer(UUID id) {
        return buscar(id, "");
    }

    public Clinica bloquear(UUID id) {
        return buscar(id, " for update");
    }

    private Clinica buscar(UUID id, String modo) {
        return db.sql("select " + COLUMNAS + " from organizacion where id = ?" + modo).param(id)
                .query(Clinica.class).optional().orElseThrow(ErrorNegocio::noEncontrado);
    }

    public Optional<Perfil> perfilDe(String especialidad) {
        return db.sql("select perfil from especialidad where codigo = ?").param(especialidad)
                .query(String.class).optional().map(Perfil::valueOf);
    }

    public boolean slugLibre(String slug, UUID propia) {
        return db.sql("select slug_libre(?::citext, ?::uuid)").params(slug, propia).query(Boolean.class).single();
    }

    public void crear(Clinica c) {
        db.sql("""
                        insert into organizacion (id, nombre, slug, tipo, perfil, especialidad, ciudad, telefono, email, modulos)
                        values (?, ?, ?::citext, ?, ?, ?, ?, ?, ?, string_to_array(?, ','))
                        """)
                .params(c.id(), c.nombre(), c.slug(), c.tipo().name(), c.perfil().name(), c.especialidad(), c.ciudad(),
                        c.telefono(), c.email(), modulos(c)).update();
        db.sql("insert into configuracion_organizacion (organizacion_id) values (?)").param(c.id()).update();
    }

    /** Guarda si nadie la cambió desde {@code c.version()} (TRV-05). */
    public void guardarDatos(Clinica c, Instant ahora) {
        exigirUna(db.sql("""
                        update organizacion set nombre = ?, tipo = ?, perfil = ?, especialidad = ?, ciudad = ?, telefono = ?,
                          email = ?, nit = ?, razon_social = ?, modulos = string_to_array(?, ','),
                          datos_completados_en = coalesce(datos_completados_en, ?), version = version + 1
                        where id = ? and version = ?
                        """)
                .params(c.nombre(), c.tipo().name(), c.perfil().name(), c.especialidad(), c.ciudad(), c.telefono(), c.email(),
                        c.nit(), c.razonSocial(), modulos(c), ahora.atOffset(ZoneOffset.UTC), c.id(), c.version()).update());
    }

    public void ponerLogo(UUID id, UUID logoId) {
        db.sql("update organizacion set logo_id = ? where id = ?").params(logoId, id).update();
    }

    /** La anterior queda reservada y seguirá redirigiendo. */
    public void cambiarSlug(Clinica c, String nuevo, Instant ahora, Instant redirigeHasta) {
        db.sql("delete from slug_anterior where slug = ?::citext and organizacion_id = ?").params(nuevo, c.id()).update();
        db.sql("insert into slug_anterior (slug, organizacion_id, expira_en) values (?::citext, ?, ?)")
                .params(c.slug(), c.id(), redirigeHasta.atOffset(ZoneOffset.UTC)).update();
        db.sql("update organizacion set slug = ?::citext, slug_cambiado_en = ? where id = ?")
                .params(nuevo, ahora.atOffset(ZoneOffset.UTC), c.id()).update();
    }

    public void cambiarEstado(UUID id, Clinica.Estado estado, String motivo) {
        db.sql("update organizacion set estado = ?, motivo_suspension = ? where id = ?").params(estado.name(), motivo, id).update();
    }

    public Reglas reglas(UUID id) {
        return db.sql("select * from configuracion_organizacion where organizacion_id = ?").param(id)
                .query(Reglas.class).optional().orElseThrow(ErrorNegocio::noEncontrado);
    }

    public void guardarReglas(UUID id, Reglas r) {
        exigirUna(db.sql("""
                        update configuracion_organizacion set reserva_online_activa = ?, anticipacion_minima_min = ?,
                          anticipacion_maxima_dias = ?, intervalo_slots_min = ?, requiere_aprobacion = ?,
                          respuesta_solicitud_horas = ?, respuesta_minima_antes_horas = ?, cancelacion_minima_horas = ?,
                          max_reprogramaciones = ?, bloqueo_tras_inasistencias = ?, accion_bloqueo = ?, formato_hora = ?, traslado_minimo_min = ?,
                          version = version + 1
                        where organizacion_id = ? and version = ?
                        """)
                .params(r.reservaOnlineActiva(), r.anticipacionMinimaMin(), r.anticipacionMaximaDias(), r.intervaloSlotsMin(),
                        r.requiereAprobacion(), r.respuestaSolicitudHoras(), r.respuestaMinimaAntesHoras(),
                        r.cancelacionMinimaHoras(), r.maxReprogramaciones(), r.bloqueoTrasInasistencias(),
                        r.accionBloqueo().name(), r.formatoHora().name(), r.trasladoMinimoMin(), id, r.version()).update());
    }

    private static String modulos(Clinica c) {
        return String.join(",", c.modulos().stream().map(Enum::name).toList());
    }

    private static void exigirUna(int filas) {
        if (filas == 0) {
            throw new OptimisticLockingFailureException("La versión cambió");
        }
    }
}
