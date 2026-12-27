package bo.prollajta.citas.identidad.web;

import bo.prollajta.citas.compartido.contexto.ContextoOrganizacion;
import bo.prollajta.citas.identidad.dominio.Permiso;
import bo.prollajta.citas.identidad.dominio.Rol;
import java.util.List;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

/**
 * Para {@code @PreAuthorize("@permisos.tiene('agenda.gestionar')")}. Los roles vienen del token, que deja de valer en
 * cuanto cambian (USR-03).
 */
@Component("permisos")
public class Permisos {

    public boolean tiene(String codigo) {
        return Permiso.de(codigo).loTiene(roles());
    }

    /** Cualquier persona del equipo de la clínica activa. */
    public boolean esMiembro() {
        return ContextoOrganizacion.actual().organizacionId() != null;
    }

    private static List<Rol> roles() {
        if (ContextoOrganizacion.actual().organizacionId() != null
                && SecurityContextHolder.getContext().getAuthentication() instanceof JwtAuthenticationToken t) {
            return t.getToken().getClaimAsStringList("roles").stream().map(Rol::valueOf).toList();
        }
        return List.of();
    }
}
