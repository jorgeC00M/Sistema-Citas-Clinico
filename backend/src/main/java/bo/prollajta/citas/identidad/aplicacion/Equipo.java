package bo.prollajta.citas.identidad.aplicacion;

import bo.prollajta.citas.auditoria.Auditoria;
import bo.prollajta.citas.compartido.Ids;
import bo.prollajta.citas.compartido.contexto.ContextoOrganizacion;
import bo.prollajta.citas.compartido.error.ErrorNegocio;
import bo.prollajta.citas.identidad.datos.Invitaciones;
import bo.prollajta.citas.identidad.datos.MembresiaRepositorio;
import bo.prollajta.citas.identidad.datos.UsuarioRepositorio;
import bo.prollajta.citas.identidad.dominio.Invitacion;
import bo.prollajta.citas.identidad.dominio.Membresia;
import bo.prollajta.citas.identidad.dominio.Rol;
import bo.prollajta.citas.identidad.dominio.Usuario;
import bo.prollajta.citas.mensajeria.Correos;
import bo.prollajta.citas.plataforma.Organizaciones;
import bo.prollajta.citas.plataforma.Organizaciones.Operacion;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * El equipo de la clínica activa: invitar, cambiar roles y suspender (USR-11 a USR-13).
 *
 * <p>Todo cambio empieza por {@link Organizaciones#bloquear()}, así que ocurren de a uno por clínica.
 */
@Service
@Transactional
public class Equipo {

    private final MembresiaRepositorio membresias;
    private final UsuarioRepositorio usuarios;
    private final Invitaciones invitaciones;
    private final Organizaciones organizaciones;
    private final EstadoAcceso estadoAcceso;
    private final Auditoria auditoria;
    private final Correos correos;
    private final Clock reloj;
    private final String appUrl;

    Equipo(MembresiaRepositorio membresias, UsuarioRepositorio usuarios, Invitaciones invitaciones, Organizaciones organizaciones,
            EstadoAcceso estadoAcceso, Auditoria auditoria, Correos correos, Clock reloj, @Value("${app.url}") String appUrl) {
        this.membresias = membresias;
        this.usuarios = usuarios;
        this.invitaciones = invitaciones;
        this.organizaciones = organizaciones;
        this.estadoAcceso = estadoAcceso;
        this.auditoria = auditoria;
        this.correos = correos;
        this.reloj = reloj;
        this.appUrl = appUrl;
    }

    public Vista ver() {
        var miembros = membresias.findByOrganizacionId(clinicaId());
        Map<UUID, Usuario> personas = usuarios.findByIdIn(miembros.stream().map(Membresia::usuarioId).toList()).stream()
                .collect(Collectors.toMap(Usuario::id, Function.identity()));
        return new Vista(miembros.stream().map(m -> new Miembro(m, personas.get(m.usuarioId()))).toList(),
                invitaciones.abiertas(), reloj.instant());
    }

    public record Miembro(Membresia membresia, Usuario usuario) {}

    public record Vista(List<Miembro> miembros, List<Invitacion> invitaciones, Instant ahora) {}

    public void invitar(String email, List<Rol> roles) {
        var clinica = bloquearActiva();
        usuarios.porEmail(email).ifPresent(u -> {
            if (!membresias.findByUsuarioId(u.id()).isEmpty()) {
                throw ErrorNegocio.campo("email", "Esa persona ya está en tu equipo.");
            }
        });
        var ahora = reloj.instant();
        invitaciones.abiertas().stream().filter(i -> i.email().equalsIgnoreCase(email)).findFirst().ifPresent(anterior -> {
            if (anterior.vigente(ahora)) {
                throw ErrorNegocio.campo("email", "Ya la invitaste. Puedes reenviarle la invitación.");
            }
            invitaciones.anular(anterior.id(), ahora);
        });
        if (roles.contains(Rol.PROFESIONAL)) {
            exigirCupo(clinica, null);
        }
        var invitacion = new Invitacion(Ids.nuevo(), email, roles, ahora.plus(Invitacion.VIGENCIA));
        var secreto = SecretoAleatorio.nuevo();
        invitaciones.crear(invitacion, secreto.hash(), yo(), ahora);
        auditoria.registrar("INVITACION_ENVIADA", "invitacion", invitacion.id(), Map.of("roles", roles));
        enviar(invitacion, secreto);
    }

    /** Reinicia los 7 días. El enlace anterior deja de servir. */
    public void reenviar(UUID invitacionId) {
        var clinica = bloquearActiva();
        var invitacion = abierta(invitacionId);
        if (invitacion.roles().contains(Rol.PROFESIONAL)) {
            exigirCupo(clinica, invitacionId);
        }
        var secreto = SecretoAleatorio.nuevo();
        invitaciones.renovar(invitacionId, secreto.hash(), reloj.instant().plus(Invitacion.VIGENCIA));
        auditoria.registrar("INVITACION_REENVIADA", "invitacion", invitacionId);
        enviar(invitacion, secreto);
    }

    public void anular(UUID invitacionId) {
        organizaciones.bloquear();
        invitaciones.anular(abierta(invitacionId).id(), reloj.instant());
        auditoria.registrar("INVITACION_ANULADA", "invitacion", invitacionId);
    }

    public void cambiarRoles(UUID membresiaId, List<Rol> roles) {
        var clinica = organizaciones.bloquear();
        var miembro = miembro(membresiaId);
        if (roles.equals(miembro.roles())) {
            return;
        }
        if (!roles.contains(Rol.ADMIN)) {
            exigirOtroAdmin(miembro);
        }
        if (miembro.activa() && roles.contains(Rol.PROFESIONAL) && !miembro.roles().contains(Rol.PROFESIONAL)) {
            exigirCupo(clinica, null);
        }
        auditoria.registrar("ROLES_CAMBIADOS", "membresia", membresiaId, Map.of("antes", miembro.roles(), "despues", roles));
        miembro.cambiarRoles(roles);
        estadoAcceso.olvidar(miembro.usuarioId());
    }

    /** Su siguiente petición ya es rechazada (USR-13). */
    public void suspender(UUID membresiaId) {
        organizaciones.bloquear();
        var miembro = miembro(membresiaId);
        if (miembro.usuarioId().equals(yo())) {
            throw ErrorNegocio.regla("ERES_TU", "No puedes suspenderte a ti.");
        }
        if (!miembro.activa()) {
            return;
        }
        exigirOtroAdmin(miembro);
        miembro.suspender();
        auditoria.registrar("MIEMBRO_SUSPENDIDO", "membresia", membresiaId);
        estadoAcceso.olvidar(miembro.usuarioId());
    }

    public void reactivar(UUID membresiaId) {
        var clinica = bloquearActiva();
        var miembro = miembro(membresiaId);
        if (miembro.activa()) {
            return;
        }
        if (miembro.roles().contains(Rol.PROFESIONAL)) {
            exigirCupo(clinica, null);
        }
        miembro.reactivar();
        auditoria.registrar("MIEMBRO_REACTIVADO", "membresia", membresiaId);
        estadoAcceso.olvidar(miembro.usuarioId());
    }

    /**
     * Límite de profesionales del plan (USR-12). Las invitaciones vigentes también ocupan lugar.
     *
     * @param sinContar invitación que se está reenviando o aceptando
     */
    void exigirCupo(Operacion clinica, UUID sinContar) {
        if (clinica.maxProfesionales() == null) {
            return;
        }
        var ahora = reloj.instant();
        long ocupados = membresias.findByOrganizacionId(clinicaId()).stream().filter(m -> m.activaCon(Rol.PROFESIONAL)).count()
                + invitaciones.abiertas().stream()
                        .filter(i -> i.vigente(ahora) && i.roles().contains(Rol.PROFESIONAL) && !i.id().equals(sinContar)).count();
        if (ocupados >= clinica.maxProfesionales()) {
            throw ErrorNegocio.regla("LIMITE_DEL_PLAN", clinica.maxProfesionales() == 1
                    ? "Tu plan incluye 1 profesional. Cambia de plan para agregar más."
                    : "Tu plan incluye " + clinica.maxProfesionales() + " profesionales. Cambia de plan para agregar más.");
        }
    }

    Operacion bloquearActiva() {
        var clinica = organizaciones.bloquear();
        if (clinica.suspendida()) {
            throw ErrorNegocio.regla("CLINICA_SUSPENDIDA", "La cuenta de la clínica está suspendida. No se puede agregar personal.");
        }
        return clinica;
    }

    private void exigirOtroAdmin(Membresia miembro) {
        if (miembro.activaCon(Rol.ADMIN) && membresias.findByOrganizacionId(clinicaId()).stream()
                .noneMatch(m -> m.activaCon(Rol.ADMIN) && !m.id().equals(miembro.id()))) {
            throw ErrorNegocio.regla("ULTIMO_ADMIN", "La clínica necesita al menos un administrador.");
        }
    }

    private Membresia miembro(UUID id) {
        return membresias.findByIdAndOrganizacionId(id, clinicaId()).orElseThrow(ErrorNegocio::noEncontrado);
    }

    private Invitacion abierta(UUID id) {
        return invitaciones.abiertas().stream().filter(i -> i.id().equals(id)).findFirst().orElseThrow(ErrorNegocio::noEncontrado);
    }

    private void enviar(Invitacion invitacion, SecretoAleatorio secreto) {
        String clinica = organizaciones.buscar(List.of(clinicaId())).getFirst().nombre();
        correos.enviar(new Correos.Correo(invitacion.email(), "Te invitaron a " + clinica, """
                Hola:

                %s te invitó a su equipo en ProLlajta Citas. Acepta la invitación en los próximos 7 días:
                %s/invitacion#%s

                Si no la esperabas, ignora este mensaje.
                """.formatted(clinica, appUrl, secreto.valor())));
    }

    private static UUID clinicaId() {
        return ContextoOrganizacion.organizacionObligatoria();
    }

    private static UUID yo() {
        return ContextoOrganizacion.actual().usuarioId();
    }
}
