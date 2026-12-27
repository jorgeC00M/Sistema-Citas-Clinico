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
    AUDITORIA_VER("auditoria.ver", Rol.ADMIN),
    SERVICIOS_GESTIONAR("servicios.gestionar", Rol.ADMIN),
    PROFESIONALES_EDITAR("profesionales.editar", Set.of(Rol.ADMIN), Set.of(Rol.PROFESIONAL)),
    HORARIOS_CONFIGURAR("horarios.configurar", Set.of(Rol.ADMIN), Set.of(Rol.PROFESIONAL)),
    // Recepción maneja todas las agendas hasta que M4 permita asignarle solo algunas.
    AGENDA_VER("agenda.ver", Set.of(Rol.ADMIN, Rol.RECEPCION), Set.of(Rol.PROFESIONAL)),
    AGENDA_BLOQUEAR_HORARIO("agenda.bloquear_horario", Set.of(Rol.ADMIN, Rol.RECEPCION), Set.of(Rol.PROFESIONAL));

    private final String codigo;
    private final Set<Rol> sobreTodo;
    private final Set<Rol> sobreLoPropio;

    Permiso(String codigo, Rol rol) {
        this(codigo, Set.of(rol), Set.of());
    }

    Permiso(String codigo, Set<Rol> sobreTodo, Set<Rol> sobreLoPropio) {
        this.codigo = codigo;
        this.sobreTodo = sobreTodo;
        this.sobreLoPropio = sobreLoPropio;
    }

    public String codigo() {
        return codigo;
    }

    /** Aunque sea solo sobre su propia agenda. */
    public boolean loTiene(Collection<Rol> deLaPersona) {
        return loTieneSobreTodo(deLaPersona) || deLaPersona.stream().anyMatch(sobreLoPropio::contains);
    }

    public boolean loTieneSobreTodo(Collection<Rol> deLaPersona) {
        return deLaPersona.stream().anyMatch(sobreTodo::contains);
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
