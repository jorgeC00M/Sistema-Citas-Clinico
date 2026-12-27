package bo.prollajta.citas.profesionales.datos;

import bo.prollajta.citas.compartido.error.ErrorNegocio;
import bo.prollajta.citas.profesionales.dominio.Servicio;
import bo.prollajta.citas.profesionales.dominio.Servicio.Plantilla;
import bo.prollajta.citas.profesionales.dominio.Servicio.Prestacion;
import java.util.List;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Repository
@Transactional(propagation = Propagation.MANDATORY)
public class ServicioRepositorio {

    private final JdbcClient db;

    ServicioRepositorio(JdbcClient db) {
        this.db = db;
    }

    public List<Servicio> todos() {
        return db.sql("select * from servicio where organizacion_id = ctx_organizacion() order by categoria nulls last, lower(nombre)")
                .query(Servicio.class).list();
    }

    public Servicio leer(UUID id) {
        return db.sql("select * from servicio where organizacion_id = ctx_organizacion() and id = ?").param(id)
                .query(Servicio.class).optional().orElseThrow(ErrorNegocio::noEncontrado);
    }

    public void crear(Servicio s) {
        sinRepetir(() -> db.sql("""
                        insert into servicio (id, organizacion_id, nombre, descripcion, categoria, especialidad, duracion_min,
                          buffer_antes_min, buffer_despues_min, precio_centavos, mostrar_precio, modalidad, visible_online,
                          requiere_aprobacion, solo_pacientes_existentes, instrucciones_previas, nombre_sensible)
                        values (?, ctx_organizacion(), ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                        """)
                .params(s.id(), s.nombre(), s.descripcion(), s.categoria(), s.especialidad(), s.duracionMin(), s.bufferAntesMin(),
                        s.bufferDespuesMin(), s.precioCentavos(), s.mostrarPrecio(), s.modalidad().name(), s.visibleOnline(),
                        s.requiereAprobacion(), s.soloPacientesExistentes(), s.instruccionesPrevias(), s.nombreSensible()).update());
    }

    /** Guarda si nadie lo cambió desde {@code s.version()} (TRV-05). */
    public void guardar(Servicio s) {
        int filas = sinRepetir(() -> db.sql("""
                        update servicio set nombre = ?, descripcion = ?, categoria = ?, especialidad = ?, duracion_min = ?,
                          buffer_antes_min = ?, buffer_despues_min = ?, precio_centavos = ?, mostrar_precio = ?, modalidad = ?,
                          visible_online = ?, requiere_aprobacion = ?, solo_pacientes_existentes = ?, instrucciones_previas = ?,
                          nombre_sensible = ?, version = version + 1
                        where organizacion_id = ctx_organizacion() and id = ? and version = ?
                        """)
                .params(s.nombre(), s.descripcion(), s.categoria(), s.especialidad(), s.duracionMin(), s.bufferAntesMin(),
                        s.bufferDespuesMin(), s.precioCentavos(), s.mostrarPrecio(), s.modalidad().name(), s.visibleOnline(),
                        s.requiereAprobacion(), s.soloPacientesExistentes(), s.instruccionesPrevias(), s.nombreSensible(), s.id(),
                        s.version()).update());
        if (filas == 0) {
            throw new OptimisticLockingFailureException("La versión cambió");
        }
    }

    public void activar(UUID id, boolean activo) {
        sinRepetir(() -> db.sql("update servicio set activo = ?, version = version + 1 where organizacion_id = ctx_organizacion() and id = ?")
                .params(activo, id).update());
    }

    private static int sinRepetir(java.util.function.IntSupplier cambio) {
        try {
            return cambio.getAsInt();
        } catch (DuplicateKeyException e) {
            throw ErrorNegocio.campo("nombre", "Ya tienes un servicio con ese nombre.");
        }
    }

    public List<Plantilla> plantillas() {
        return db.sql("select * from plantilla_servicio order by id").query(Plantilla.class).list();
    }

    // ---------------------------------------------------------- quién lo presta

    public List<Prestacion> prestaciones() {
        return db.sql("select servicio_id, profesional_id, duracion_min, precio_centavos from servicio_profesional where organizacion_id = ctx_organizacion()")
                .query(Prestacion.class).list();
    }

    public void asignar(Prestacion p) {
        db.sql("""
                        insert into servicio_profesional (organizacion_id, servicio_id, profesional_id, duracion_min, precio_centavos)
                        values (ctx_organizacion(), ?, ?, ?, ?)
                        """)
                .params(p.servicioId(), p.profesionalId(), p.duracionMin(), p.precioCentavos()).update();
    }

    public void quitarTodosDe(UUID profesionalId) {
        db.sql("delete from servicio_profesional where organizacion_id = ctx_organizacion() and profesional_id = ?")
                .param(profesionalId).update();
    }
}
