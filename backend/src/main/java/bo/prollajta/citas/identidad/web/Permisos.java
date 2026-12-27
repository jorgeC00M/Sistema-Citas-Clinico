package bo.prollajta.citas.identidad.web;

import bo.prollajta.citas.compartido.contexto.ContextoOrganizacion;
import bo.prollajta.citas.compartido.error.ErrorNegocio;
import bo.prollajta.citas.identidad.dominio.Permiso;
import bo.prollajta.citas.identidad.dominio.Rol;
import bo.prollajta.citas.profesionales.Profesionales;
import java.util.List;
import java.util.UUID;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

/**
 * Para {@code @PreAuthorize("@permisos.tiene('agenda.gestionar')")}. Los roles vienen del token, que deja de valer en
 * cuanto cambian (USR-03).
 */
@Component("permisos")
public class Permisos {

    private final Profesionales profesionales;

    Permisos(Profesionales profesionales) {
        this.profesionales = profesionales;
    }

    public boolean tiene(String codigo) {
        return Permiso.de(codigo).loTiene(roles());
    }

    /**
     * Para {@code @PreAuthorize("@permisos.sobre('agenda.ver', #id)")}. Quien solo puede con lo suyo recibe 404 si pide lo
     * de un colega, igual que si no existiera (03 §7).
     */
    public boolean sobre(String codigo, UUID profesionalId) {
        var permiso = Permiso.de(codigo);
        if (!permiso.loTiene(roles())) {
            return false;
        }
        if (!permiso.loTieneSobreTodo(roles()) && !profesionales.esDe(profesionalId, ContextoOrganizacion.actual().usuarioId())) {
            throw ErrorNegocio.noEncontrado();
        }
        return true;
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
