package bo.prollajta.citas.compartido.error;

import bo.prollajta.citas.compartido.web.DatosPeticion;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.springframework.http.MediaType;
import tools.jackson.databind.json.JsonMapper;

public record RespuestaError(Detalle error) {

    public record Detalle(String codigo, String mensaje, Map<String, Object> detalles, String requestId) {}

    public static RespuestaError de(String codigo, String mensaje, Map<String, Object> detalles) {
        return new RespuestaError(new Detalle(codigo, mensaje, detalles, DatosPeticion.requestId()));
    }

    /** Para los filtros, que se ejecutan antes de llegar a los controladores. */
    public static void escribir(HttpServletResponse respuesta, JsonMapper json, ErrorNegocio e) throws IOException {
        respuesta.setStatus(e.estado().value());
        respuesta.setContentType(MediaType.APPLICATION_JSON_VALUE);
        respuesta.setCharacterEncoding(StandardCharsets.UTF_8.name());
        json.writeValue(respuesta.getOutputStream(), de(e.codigo(), e.getMessage(), e.detalles()));
    }
}
