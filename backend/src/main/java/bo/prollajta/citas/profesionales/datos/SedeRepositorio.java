package bo.prollajta.citas.profesionales.datos;

import bo.prollajta.citas.compartido.error.ErrorNegocio;
import bo.prollajta.citas.profesionales.dominio.Sede;
import java.util.List;
import java.util.UUID;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Repository
@Transactional(propagation = Propagation.MANDATORY)
public class SedeRepositorio {

    private final JdbcClient db;

    SedeRepositorio(JdbcClient db) {
        this.db = db;
    }

    public List<Sede> todas() {
        return db.sql("select * from sede where organizacion_id = ctx_organizacion() order by creado_en, id").query(Sede.class).list();
    }

    public Sede leer(UUID id) {
        return db.sql("select * from sede where organizacion_id = ctx_organizacion() and id = ?").param(id)
                .query(Sede.class).optional().orElseThrow(ErrorNegocio::noEncontrado);
    }

    public void crear(Sede s) {
        db.sql("""
                        insert into sede (id, organizacion_id, nombre, direccion, referencia, ciudad, departamento, latitud, longitud,
                          telefono, whatsapp, zona_horaria, instrucciones_llegada)
                        values (?, ctx_organizacion(), ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                        """)
                .params(s.id(), s.nombre(), s.direccion(), s.referencia(), s.ciudad(), nombre(s.departamento()), s.latitud(),
                        s.longitud(), s.telefono(), s.whatsapp(), s.zonaHoraria(), s.instruccionesLlegada()).update();
    }

    /** Guarda si nadie la cambió desde {@code s.version()} (TRV-05). */
    public void guardar(Sede s) {
        int filas = db.sql("""
                        update sede set nombre = ?, direccion = ?, referencia = ?, ciudad = ?, departamento = ?, latitud = ?,
                          longitud = ?, telefono = ?, whatsapp = ?, instrucciones_llegada = ?, version = version + 1
                        where organizacion_id = ctx_organizacion() and id = ? and version = ?
                        """)
                .params(s.nombre(), s.direccion(), s.referencia(), s.ciudad(), nombre(s.departamento()), s.latitud(), s.longitud(),
                        s.telefono(), s.whatsapp(), s.instruccionesLlegada(), s.id(), s.version()).update();
        if (filas == 0) {
            throw new OptimisticLockingFailureException("La versión cambió");
        }
    }

    public void activar(UUID id, boolean activa) {
        db.sql("update sede set activa = ?, version = version + 1 where organizacion_id = ctx_organizacion() and id = ?")
                .params(activa, id).update();
    }

    private static String nombre(Enum<?> valor) {
        return valor == null ? null : valor.name();
    }
}
