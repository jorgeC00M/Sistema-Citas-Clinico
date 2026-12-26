package bo.prollajta.citas.compartido.web;

import org.slf4j.MDC;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/** Desde dónde llega la petición. Vacío en tareas y eventos. */
public record DatosPeticion(String ip, String userAgent) {

    static final String REQUEST_ID = "request_id";

    public static DatosPeticion actual() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes atributos) {
            var peticion = atributos.getRequest();
            String agente = peticion.getHeader("User-Agent");
            return new DatosPeticion(
                    peticion.getRemoteAddr(),
                    agente == null ? null : agente.substring(0, Math.min(agente.length(), 300)));
        }
        return new DatosPeticion(null, null);
    }

    public static String requestId() {
        return MDC.get(REQUEST_ID);
    }
}
