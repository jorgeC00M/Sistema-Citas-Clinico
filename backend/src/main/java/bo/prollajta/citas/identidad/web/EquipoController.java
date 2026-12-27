package bo.prollajta.citas.identidad.web;

import static bo.prollajta.citas.compartido.Textos.SIN_CONTROL;

import bo.prollajta.citas.compartido.Textos;
import bo.prollajta.citas.compartido.contexto.ContextoOrganizacion;
import bo.prollajta.citas.compartido.web.Limites;
import bo.prollajta.citas.identidad.aplicacion.Equipo;
import bo.prollajta.citas.identidad.dominio.Membresia;
import bo.prollajta.citas.identidad.dominio.Rol;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/equipo")
@PreAuthorize("@permisos.tiene('equipo.gestionar')")
class EquipoController {

    private final Equipo equipo;
    private final Limites limites;

    EquipoController(Equipo equipo, Limites limites) {
        this.equipo = equipo;
        this.limites = limites;
    }

    record MiembroVista(UUID id, String nombre, String email, List<Rol> roles, Membresia.Estado estado, boolean soyYo) {}

    record InvitacionVista(UUID id, String email, List<Rol> roles, Instant expiraEn, boolean vencida) {}

    record EquipoVista(List<MiembroVista> miembros, List<InvitacionVista> invitaciones) {}

    record InvitacionNueva(
            @NotBlank(message = "Escribe el correo.") @Email(message = "El correo no es válido.")
            @Size(max = 254, message = "El correo es muy largo.") String email,
            @NotEmpty(message = "Elige al menos un rol.") Set<Rol> roles,
            @Schema(nullable = true) UUID profesionalId,
            @Schema(nullable = true) @Size(max = 80, message = "Usa hasta 80 letras.")
            @Pattern(regexp = SIN_CONTROL, message = "El nombre tiene símbolos no permitidos.") String nombreProfesional) {}

    record RolesNuevos(@NotEmpty(message = "Elige al menos un rol.") Set<Rol> roles) {}

    @GetMapping
    EquipoVista verEquipo() {
        var v = equipo.ver();
        var yo = ContextoOrganizacion.actual().usuarioId();
        return new EquipoVista(
                v.miembros().stream().map(m -> new MiembroVista(m.membresia().id(),
                                m.usuario().nombre() + " " + m.usuario().apellido(), m.usuario().email(), m.membresia().roles(),
                                m.membresia().estado(), m.usuario().id().equals(yo)))
                        .sorted(Comparator.comparing(MiembroVista::nombre)).toList(),
                v.invitaciones().stream().map(i -> new InvitacionVista(i.id(), i.email(), i.roles(), i.expiraEn(), !i.vigente(v.ahora()))).toList());
    }

    @PostMapping("/invitaciones")
    @ResponseStatus(HttpStatus.CREATED)
    void invitar(@Valid @RequestBody InvitacionNueva d) {
        limitarCorreos();
        equipo.invitar(d.email().strip(), ordenados(d.roles()), d.profesionalId(), Textos.opcional(d.nombreProfesional()));
    }

    @PostMapping("/invitaciones/{id}/reenviar")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void reenviarInvitacion(@PathVariable UUID id) {
        limitarCorreos();
        equipo.reenviar(id);
    }

    @DeleteMapping("/invitaciones/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void anularInvitacion(@PathVariable UUID id) {
        equipo.anular(id);
    }

    @PutMapping("/miembros/{id}/roles")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void cambiarRoles(@PathVariable UUID id, @Valid @RequestBody RolesNuevos d) {
        equipo.cambiarRoles(id, ordenados(d.roles()));
    }

    @PostMapping("/miembros/{id}/suspender")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void suspenderMiembro(@PathVariable UUID id) {
        equipo.suspender(id);
    }

    @PostMapping("/miembros/{id}/reactivar")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void reactivarMiembro(@PathVariable UUID id) {
        equipo.reactivar(id);
    }

    /** Evita usar el sistema para enviar correo no deseado. */
    private void limitarCorreos() {
        limites.gastar("invitar-clinica", ContextoOrganizacion.organizacionObligatoria().toString(), 30, Duration.ofHours(1));
    }

    private static List<Rol> ordenados(Set<Rol> roles) {
        return roles.stream().sorted().toList();
    }
}
