package bo.prollajta.citas.profesionales.datos;

import bo.prollajta.citas.compartido.error.ErrorNegocio;
import bo.prollajta.citas.profesionales.dominio.Profesional;
import bo.prollajta.citas.profesionales.dominio.Profesional.Datos;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Repository
@Transactional(propagation = Propagation.MANDATORY)
public class ProfesionalRepositorio {

    private static final String LEER = """
            select id, usuario_id, nombre_publico, titulo, array_to_string(especialidades, ',') as especialidades, matricula,
              colegio, biografia, array_to_string(idiomas, ',') as idiomas, foto_id, slug, color, visible_online,
              acepta_nuevos_pacientes, activo, preferente, version, horario_version
            from profesional where organizacion_id = ctx_organizacion()""";
    private static final String CAMBIAR = "update profesional set %s where organizacion_id = ctx_organizacion() and id = ?";

    private final JdbcClient db;

    ProfesionalRepositorio(JdbcClient db) {
        this.db = db;
    }

    public List<Profesional> todos() {
        return db.sql(LEER + " order by creado_en, id").query(Profesional.class).list();
    }

    public Profesional leer(UUID id) {
        return buscar(id).orElseThrow(ErrorNegocio::noEncontrado);
    }

    public Optional<Profesional> buscar(UUID id) {
        return db.sql(LEER + " and id = ?").param(id).query(Profesional.class).optional();
    }

    public Profesional bloquear(UUID id) {
        return db.sql(LEER + " and id = ? for update").param(id).query(Profesional.class).optional()
                .orElseThrow(ErrorNegocio::noEncontrado);
    }

    public Optional<Profesional> deUsuario(UUID usuarioId) {
        return db.sql(LEER + " and usuario_id = ?").param(usuarioId).query(Profesional.class).optional();
    }

    public void crear(UUID id, UUID usuarioId, String slug, Datos d) {
        db.sql("""
                        insert into profesional (id, organizacion_id, usuario_id, nombre_publico, titulo, especialidades, matricula,
                          colegio, biografia, idiomas, slug, color, visible_online, acepta_nuevos_pacientes)
                        values (?, ctx_organizacion(), ?, ?, ?, string_to_array(?, ','), ?, ?, ?, string_to_array(?, ','), ?, ?, ?, ?)
                        """)
                .params(id, usuarioId, d.nombrePublico(), d.titulo(), String.join(",", d.especialidades()), d.matricula(),
                        d.colegio(), d.biografia(), String.join(",", d.idiomas()), slug, d.color(), d.visibleOnline(),
                        d.aceptaNuevosPacientes()).update();
    }

    /** Guarda si nadie lo cambió desde {@code d.version()} (TRV-05). */
    public void guardar(UUID id, Datos d) {
        int filas = db.sql("""
                        update profesional set nombre_publico = ?, titulo = ?, especialidades = string_to_array(?, ','), matricula = ?,
                          colegio = ?, biografia = ?, idiomas = string_to_array(?, ','), color = coalesce(?, color), visible_online = ?,
                          acepta_nuevos_pacientes = ?, version = version + 1
                        where organizacion_id = ctx_organizacion() and id = ? and version = ?
                        """)
                .params(d.nombrePublico(), d.titulo(), String.join(",", d.especialidades()), d.matricula(), d.colegio(),
                        d.biografia(), String.join(",", d.idiomas()), d.color(), d.visibleOnline(), d.aceptaNuevosPacientes(), id,
                        d.version()).update();
        if (filas == 0) {
            throw new OptimisticLockingFailureException("La versión cambió");
        }
    }

    public void vincular(UUID id, UUID usuarioId) {
        db.sql(CAMBIAR.formatted("usuario_id = ?")).params(usuarioId, id).update();
    }

    public void activar(UUID id, boolean activo) {
        db.sql(CAMBIAR.formatted("activo = ?")).params(activo, id).update();
    }

    public void ponerFoto(UUID id, UUID fotoId) {
        db.sql(CAMBIAR.formatted("foto_id = ?")).params(fotoId, id).update();
    }

    public void subirHorarioVersion(UUID id) {
        db.sql(CAMBIAR.formatted("horario_version = horario_version + 1")).param(id).update();
    }

    public void preferir(Collection<UUID> ids) {
        db.sql("update profesional set preferente = (id = any(string_to_array(?, ',')::uuid[])) where organizacion_id = ctx_organizacion()")
                .param(String.join(",", ids.stream().map(UUID::toString).toList())).update();
    }
}
