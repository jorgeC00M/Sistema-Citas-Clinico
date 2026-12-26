package bo.prollajta.citas.auditoria;

import bo.prollajta.citas.compartido.contexto.ContextoOrganizacion;
import bo.prollajta.citas.compartido.web.DatosPeticion;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/**
 * Se registra dentro de la transacción del cambio: o quedan los dos, o ninguno (TRV-15). La clínica sale del contexto.
 */
@Service
@Transactional(propagation = Propagation.MANDATORY)
public class Auditoria {

    private final JdbcClient db;
    private final JsonMapper json;

    Auditoria(JdbcClient db, JsonMapper json) {
        this.db = db;
        this.json = json;
    }

    public void registrar(String accion, String entidad, UUID entidadId) {
        registrar(accion, entidad, entidadId, Map.of());
    }

    /** @param cambios nunca datos clínicos, contraseñas ni códigos */
    public void registrar(String accion, String entidad, UUID entidadId, Map<String, ?> cambios) {
        var contexto = ContextoOrganizacion.actual();
        var peticion = DatosPeticion.actual();
        db.sql("""
                        insert into auditoria (organizacion_id, usuario_id, accion, entidad, entidad_id, cambios, ip, user_agent)
                        values (:organizacion::uuid, :usuario::uuid, :accion, :entidad, :entidadId::uuid, :cambios::jsonb, :ip::inet, :agente)
                        """)
                .param("organizacion", contexto.organizacionId())
                .param("usuario", contexto.usuarioId())
                .param("accion", accion)
                .param("entidad", entidad)
                .param("entidadId", entidadId)
                .param("cambios", cambios.isEmpty() ? null : json.writeValueAsString(cambios))
                .param("ip", peticion.ip())
                .param("agente", peticion.userAgent())
                .update();
    }
}
