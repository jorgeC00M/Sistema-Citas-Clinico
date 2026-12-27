package bo.prollajta.citas.compartido.error;

import java.util.Map;
import org.springframework.http.HttpStatus;

/** Error previsto que se muestra al usuario, con el formato único de TRV-03. */
public class ErrorNegocio extends RuntimeException {

    private final HttpStatus estado;
    private final String codigo;
    private final Map<String, Object> detalles;

    public ErrorNegocio(HttpStatus estado, String codigo, String mensaje) {
        this(estado, codigo, mensaje, Map.of());
    }

    public ErrorNegocio(HttpStatus estado, String codigo, String mensaje, Map<String, Object> detalles) {
        super(mensaje, null, false, false);
        this.estado = estado;
        this.codigo = codigo;
        this.detalles = detalles;
    }

    /** También para lo que existe en otra clínica: no se revela que existe (TRV-02). */
    public static ErrorNegocio noEncontrado() {
        return new ErrorNegocio(HttpStatus.NOT_FOUND, "NO_ENCONTRADO", "No encontrado.");
    }

    /** Error de un solo campo del formulario. */
    public static ErrorNegocio campo(String campo, String motivo) {
        return new ErrorNegocio(HttpStatus.BAD_REQUEST, "DATOS_INVALIDOS", "Revisa los datos marcados.", Map.of(campo, motivo));
    }

    public static ErrorNegocio conflicto(String codigo, String mensaje) {
        return new ErrorNegocio(HttpStatus.CONFLICT, codigo, mensaje);
    }

    public static ErrorNegocio regla(String codigo, String mensaje) {
        return new ErrorNegocio(HttpStatus.UNPROCESSABLE_CONTENT, codigo, mensaje);
    }

    public static ErrorNegocio sesionVencida() {
        return new ErrorNegocio(HttpStatus.UNAUTHORIZED, "SESION_VENCIDA", "Tu sesión venció. Vuelve a ingresar.");
    }

    public static ErrorNegocio enlaceVencido() {
        return regla("ENLACE_VENCIDO", "El enlace ya se usó o venció. Pide uno nuevo.");
    }

    public static ErrorNegocio demasiadosIntentos() {
        return new ErrorNegocio(
                HttpStatus.TOO_MANY_REQUESTS, "DEMASIADOS_INTENTOS", "Demasiados intentos. Espera unos minutos.");
    }

    public HttpStatus estado() {
        return estado;
    }

    public String codigo() {
        return codigo;
    }

    public Map<String, Object> detalles() {
        return detalles;
    }
}
