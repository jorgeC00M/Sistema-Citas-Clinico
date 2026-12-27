package bo.prollajta.citas.identidad.web;

import bo.prollajta.citas.compartido.contexto.Contexto;
import bo.prollajta.citas.compartido.contexto.ContextoOrganizacion;
import bo.prollajta.citas.compartido.error.ErrorNegocio;
import bo.prollajta.citas.compartido.error.RespuestaError;
import bo.prollajta.citas.identidad.aplicacion.EstadoAcceso;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.json.JsonMapper;

/** Comprueba que el token siga valiendo y fija la clínica activa para el resto de la petición (TRV-01, USR-03). */
class FiltroAcceso extends OncePerRequestFilter {

    private final EstadoAcceso estado;
    private final JsonMapper json;

    FiltroAcceso(EstadoAcceso estado, JsonMapper json) {
        this.estado = estado;
        this.json = json;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest peticion, HttpServletResponse respuesta, FilterChain cadena)
            throws ServletException, IOException {
        if (!(SecurityContextHolder.getContext().getAuthentication() instanceof JwtAuthenticationToken autenticacion)) {
            cadena.doFilter(peticion, respuesta);
            return;
        }
        Jwt jwt = autenticacion.getToken();
        UUID usuarioId = UUID.fromString(jwt.getSubject());
        UUID organizacionId = jwt.hasClaim("organizacionId") ? UUID.fromString(jwt.getClaimAsString("organizacionId")) : null;
        Number version = jwt.getClaim("permisosVersion");
        UUID sesionId = UUID.fromString(jwt.getClaimAsString("sid"));
        if (!estado.vale(usuarioId, sesionId, organizacionId, version == null ? 0 : version.intValue(),
                autenticacion.getAuthorities().stream().anyMatch(a -> "ROLE_SUPERADMIN".equals(a.getAuthority())))) {
            SecurityContextHolder.clearContext();
            RespuestaError.escribir(respuesta, json, ErrorNegocio.sesionVencida());
            return;
        }
        MDC.put("usuario_id", usuarioId.toString());
        if (organizacionId != null) {
            MDC.put("organizacion_id", organizacionId.toString());
        }
        try {
            ContextoOrganizacion.ejecutar(Contexto.de(organizacionId, usuarioId), () -> {
                cadena.doFilter(peticion, respuesta);
                return null;
            });
        } catch (IOException | ServletException | RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new ServletException(e);
        }
    }
}
