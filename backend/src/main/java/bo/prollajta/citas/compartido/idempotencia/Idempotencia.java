package bo.prollajta.citas.compartido.idempotencia;

import bo.prollajta.citas.compartido.cifrado.Llavero;
import bo.prollajta.citas.compartido.contexto.ContextoOrganizacion;
import bo.prollajta.citas.compartido.error.ErrorNegocio;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/**
 * Evita que un doble clic o un reintento repita una operación (TRV-04).
 *
 * <p>La clave se guarda en la misma transacción que el cambio: si dos peticiones iguales llegan juntas, la segunda
 * espera a la primera y recibe su misma respuesta; si la primera falla, la clave no queda ocupada.
 */
@Component
@Transactional(propagation = Propagation.MANDATORY)
public class Idempotencia {

    private static final String USO = "idempotencia.respuesta";

    private final JdbcClient db;
    private final JsonMapper json;
    private final Llavero llavero;

    Idempotencia(JdbcClient db, JsonMapper json, Llavero llavero) {
        this.db = db;
        this.json = json;
        this.llavero = llavero;
    }

    /**
     * @param ambito quién y qué, por ejemplo {@code citas.crear:<usuario>}
     * @param clave valor de la cabecera Idempotency-Key; si falta, la operación se ejecuta sin protección
     */
    public <T> T ejecutar(String ambito, String clave, Object peticion, Class<T> tipo, Supplier<T> operacion) {
        if (clave == null) {
            return operacion.get();
        }
        if (clave.length() < 8 || clave.length() > 100) {
            throw new ErrorNegocio(HttpStatus.BAD_REQUEST, "CLAVE_INVALIDA", "La clave de idempotencia no es válida.");
        }
        UUID organizacion = ContextoOrganizacion.organizacionObligatoria();
        byte[] hash = resumen(json.writeValueAsBytes(peticion));
        int nuevas = db.sql("""
                        insert into idempotencia (organizacion_id, ambito, clave, peticion_hash)
                        values (:organizacion, :ambito, :clave, :hash)
                        on conflict (organizacion_id, ambito, clave) do nothing
                        """)
                .param("organizacion", organizacion).param("ambito", ambito).param("clave", clave).param("hash", hash)
                .update();
        if (nuevas == 0) {
            return repetir(organizacion, ambito, clave, hash, tipo);
        }
        T respuesta = operacion.get();
        db.sql("""
                        update idempotencia set respuesta_cifrada = :respuesta
                        where organizacion_id = :organizacion and ambito = :ambito and clave = :clave
                        """)
                .param("respuesta", llavero.cifrar(json.writeValueAsString(respuesta), organizacion, USO))
                .param("organizacion", organizacion).param("ambito", ambito).param("clave", clave)
                .update();
        return respuesta;
    }

    private <T> T repetir(UUID organizacion, String ambito, String clave, byte[] hash, Class<T> tipo) {
        var guardada = db.sql("""
                        select peticion_hash, respuesta_cifrada from idempotencia
                        where organizacion_id = :organizacion and ambito = :ambito and clave = :clave
                        """)
                .param("organizacion", organizacion).param("ambito", ambito).param("clave", clave)
                .query((fila, n) -> new Guardada(fila.getBytes(1), fila.getString(2)))
                .single();
        if (!MessageDigest.isEqual(guardada.hash(), hash)) {
            throw new ErrorNegocio(
                    HttpStatus.CONFLICT, "CLAVE_REUTILIZADA", "Esta operación ya se hizo con otros datos.");
        }
        return json.readValue(llavero.descifrar(guardada.respuesta(), organizacion, USO), tipo);
    }

    private static byte[] resumen(byte[] datos) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(datos);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private record Guardada(byte[] hash, String respuesta) {}
}
