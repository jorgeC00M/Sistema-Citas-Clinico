package bo.prollajta.citas.identidad.dominio;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Set;

/** Qué puede hacer cada rol (03 §5). Cada módulo agrega aquí los suyos. */
public enum Permiso {
    EQUIPO_GESTIONAR("equipo.gestionar", Rol.ADMIN),
    CONFIGURACION_ORGANIZACION("configuracion.organizacion", Rol.ADMIN),
    PLAN_GESTIONAR("plan.gestionar", Rol.ADMIN),
    AUDITORIA_VER("auditoria.ver", Rol.ADMIN);

    private final String codigo;
    private final Set<Rol> roles;

    Permiso(String codigo, Rol... roles) {
        this.codigo = codigo;
        this.roles = Set.of(roles);
    }

    public String codigo() {
        return codigo;
    }

    public boolean loTiene(Collection<Rol> deLaPersona) {
        return deLaPersona.stream().anyMatch(roles::contains);
    }

    /** @throws IllegalArgumentException si un controlador pide un permiso que no existe */
    public static Permiso de(String codigo) {
        return Arrays.stream(values()).filter(p -> p.codigo.equals(codigo)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Permiso desconocido: " + codigo));
    }

    public static List<String> codigosDe(Collection<Rol> roles) {
        return Arrays.stream(values()).filter(p -> p.loTiene(roles)).map(Permiso::codigo).toList();
    }
}
