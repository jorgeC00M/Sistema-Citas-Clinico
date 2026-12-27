package bo.prollajta.citas.identidad.aplicacion;

import bo.prollajta.citas.auditoria.Auditoria;
import bo.prollajta.citas.compartido.Ids;
import bo.prollajta.citas.compartido.contexto.Contexto;
import bo.prollajta.citas.compartido.contexto.Transacciones;
import bo.prollajta.citas.compartido.error.ErrorNegocio;
import bo.prollajta.citas.identidad.datos.Invitaciones;
import bo.prollajta.citas.identidad.datos.MembresiaRepositorio;
import bo.prollajta.citas.identidad.datos.SesionRepositorio;
import bo.prollajta.citas.identidad.datos.UsuarioRepositorio;
import bo.prollajta.citas.identidad.dominio.Invitacion;
import bo.prollajta.citas.identidad.dominio.Membresia;
import bo.prollajta.citas.identidad.dominio.Rol;
import bo.prollajta.citas.identidad.dominio.Sesion;
import bo.prollajta.citas.identidad.dominio.Usuario;
import bo.prollajta.citas.plataforma.Organizaciones;
import bo.prollajta.citas.profesionales.Profesionales;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** Quien abre el enlace demuestra que el correo es suyo; el enlace es lo único que tiene (USR-11). */
@Service
public class AceptarInvitacion {

    private final Transacciones transacciones;
    private final Invitaciones invitaciones;
    private final UsuarioRepositorio usuarios;
    private final MembresiaRepositorio membresias;
    private final SesionRepositorio sesiones;
    private final Organizaciones organizaciones;
    private final Profesionales profesionales;
    private final Contrasenas contrasenas;
    private final EstadoAcceso estadoAcceso;
    private final Auditoria auditoria;
    private final Clock reloj;

    AceptarInvitacion(Transacciones transacciones, Invitaciones invitaciones, UsuarioRepositorio usuarios,
            MembresiaRepositorio membresias, SesionRepositorio sesiones, Organizaciones organizaciones, Profesionales profesionales,
            Contrasenas contrasenas, EstadoAcceso estadoAcceso, Auditoria auditoria, Clock reloj) {
        this.transacciones = transacciones;
        this.invitaciones = invitaciones;
        this.usuarios = usuarios;
        this.membresias = membresias;
        this.sesiones = sesiones;
        this.organizaciones = organizaciones;
        this.profesionales = profesionales;
        this.contrasenas = contrasenas;
        this.estadoAcceso = estadoAcceso;
        this.auditoria = auditoria;
        this.reloj = reloj;
    }

    /** @param tieneCuenta si es falso, debe escribir su nombre y elegir una contraseña */
    public record Detalle(String clinica, String email, List<Rol> roles, boolean tieneCuenta) {}

    /** @param password nula si ya tiene cuenta */
    public record Datos(String nombre, String apellido, String password) {

        @Override
        public String toString() {
            return "Datos[ocultos]";
        }
    }

    public Detalle consultar(String token) {
        byte[] hash = new SecretoAleatorio(token).hash();
        UUID clinicaId = clinicaDe(hash);
        return transacciones.en(Contexto.de(clinicaId, null), () -> {
            var invitacion = vigente(hash);
            return new Detalle(organizaciones.buscar(List.of(clinicaId)).getFirst().nombre(), invitacion.email(),
                    invitacion.roles(), conCuenta(invitacion.email()));
        });
    }

    public void ejecutar(String token, Datos datos) {
        byte[] hash = new SecretoAleatorio(token).hash();
        UUID clinicaId = clinicaDe(hash);
        String email = transacciones.en(Contexto.de(clinicaId, null), () -> vigente(hash).email());
        boolean tieneCuenta = conCuenta(email);
        if (!tieneCuenta && (datos.nombre() == null || datos.apellido() == null || datos.password() == null)) {
            throw ErrorNegocio.campo("password", "Completa tus datos y elige una contraseña.");
        }
        String hashPassword = tieneCuenta ? null : contrasenas.codificar(datos.password());
        UUID usuarioId = usuarios.porEmail(email).map(Usuario::id).orElseGet(Ids::nuevo);

        transacciones.hacerEn(Contexto.de(clinicaId, usuarioId), () -> {
            organizaciones.bloquear().exigirActiva();
            var invitacion = vigente(hash);
            if (!tieneCuenta) {
                prepararCuenta(usuarioId, email, datos, hashPassword);
            }
            membresias.save(new Membresia(usuarioId, clinicaId, invitacion.roles()));
            if (invitacion.profesionalId() != null) {
                profesionales.vincular(invitacion.profesionalId(), usuarioId);
            } else if (invitacion.roles().contains(Rol.PROFESIONAL)) {
                // Invitaciones enviadas antes de que existieran los perfiles.
                var u = usuarios.findById(usuarioId).orElseThrow();
                profesionales.darPerfil(usuarioId, u.nombre() + " " + u.apellido());
            }
            invitaciones.aceptar(invitacion.id(), reloj.instant());
            auditoria.registrar("INVITACION_ACEPTADA", "invitacion", invitacion.id());
            estadoAcceso.olvidar(usuarioId);
        });
    }

    /**
     * Si alguien ya había registrado ese correo sin confirmarlo, no se sabe si era su dueño: se cambia la contraseña y
     * se cierran sus sesiones, para que no entre a la clínica con la cuenta que preparó.
     */
    private void prepararCuenta(UUID usuarioId, String email, Datos datos, String hashPassword) {
        var ahora = reloj.instant();
        var usuario = usuarios.bloquear(usuarioId).orElse(null);
        if (usuario == null) {
            usuario = usuarios.saveAndFlush(new Usuario(usuarioId, email, datos.nombre(), datos.apellido(), null, hashPassword));
        } else {
            usuario.tomarPosesion(datos.nombre(), datos.apellido(), hashPassword);
            sesiones.bloquearAbiertas(usuarioId).forEach(s -> s.revocar(Sesion.Motivo.CAMBIO_PASSWORD, ahora));
        }
        usuario.verificarEmail(ahora);
    }

    private boolean conCuenta(String email) {
        return usuarios.porEmail(email).filter(Usuario::emailVerificado).isPresent();
    }

    private UUID clinicaDe(byte[] hash) {
        return transacciones.en(Contexto.soloUsuario(null), () -> invitaciones.clinicaDe(hash)).orElseThrow(ErrorNegocio::enlaceVencido);
    }

    private Invitacion vigente(byte[] hash) {
        return invitaciones.abiertaPorHash(hash).filter(i -> i.vigente(reloj.instant())).orElseThrow(ErrorNegocio::enlaceVencido);
    }
}
