package bo.prollajta.citas.compartido.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/** Da a cada petición un identificador que aparece en los logs y en los errores. */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
class FiltroPeticion extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest peticion, HttpServletResponse respuesta, FilterChain cadena)
            throws ServletException, IOException {
        String id = UUID.randomUUID().toString();
        MDC.put(DatosPeticion.REQUEST_ID, id);
        respuesta.setHeader("X-Request-Id", id);
        try {
            cadena.doFilter(peticion, respuesta);
        } finally {
            MDC.clear();
        }
    }
}
