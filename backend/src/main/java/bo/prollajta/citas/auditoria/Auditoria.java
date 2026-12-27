package bo.prollajta.citas.auditoria;

import bo.prollajta.citas.compartido.contexto.ContextoOrganizacion;
import bo.prollajta.citas.compartido.web.DatosPeticion;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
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

    /** Guarda solo los campos que cambiaron, con su valor anterior y el nuevo. Sin cambios no registra nada. */
    public void registrarCambio(String accion, String entidad, UUID entidadId, Object antes, Object despues) {
        Map<?, ?> previos = json.convertValue(antes, Map.class);
        Map<?, ?> nuevos = json.convertValue(despues, Map.class);
        var cambios = new LinkedHashMap<String, Object>();
        nuevos.forEach((campo, valor) -> {
            if (!campo.equals("version") && !Objects.equals(previos.get(campo), valor)) {
                var par = new LinkedHashMap<String, Object>();
                par.put("antes", previos.get(campo));
                par.put("despues", valor);
                cambios.put(campo.toString(), par);
            }
        });
        if (!cambios.isEmpty()) {
            registrar(accion, entidad, entidadId, cambios);
        }
    }

    /** Lo más reciente primero. */
    public List<Registro> listar(Instant antesDe, UUID antesDeId, int limite) {
        return db.sql("""
                        select id, usuario_id, accion, entidad, cambios::text as cambios, creado_en from auditoria
                        where organizacion_id = :organizacion
                          and (:antesDe::timestamptz is null or (creado_en, id) < (:antesDe::timestamptz, :antesDeId::uuid))
                        order by creado_en desc, id desc limit :limite
                        """)
                .param("organizacion", ContextoOrganizacion.organizacionObligatoria())
                .param("antesDe", antesDe == null ? null : antesDe.atOffset(ZoneOffset.UTC))
                .param("antesDeId", antesDeId).param("limite", limite)
                .query(Registro.class).list();
    }

    /** @param cambios texto JSON, o nulo */
    public record Registro(UUID id, UUID usuarioId, String accion, String entidad, String cambios, Instant creadoEn) {}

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
