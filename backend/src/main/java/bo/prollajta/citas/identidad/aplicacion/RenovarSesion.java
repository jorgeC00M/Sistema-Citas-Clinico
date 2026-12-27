package bo.prollajta.citas.identidad.aplicacion;

import bo.prollajta.citas.auditoria.Auditoria;
import bo.prollajta.citas.compartido.contexto.Contexto;
import bo.prollajta.citas.compartido.contexto.Transacciones;
import bo.prollajta.citas.compartido.error.ErrorNegocio;
import bo.prollajta.citas.identidad.datos.MembresiaRepositorio;
import bo.prollajta.citas.identidad.datos.SesionRepositorio;
import bo.prollajta.citas.identidad.datos.SesionTokenRepositorio;
import bo.prollajta.citas.identidad.datos.UsuarioRepositorio;
import bo.prollajta.citas.identidad.dominio.Membresia;
import bo.prollajta.citas.identidad.dominio.Sesion;
import bo.prollajta.citas.identidad.dominio.SesionToken;
import bo.prollajta.citas.identidad.dominio.Usuario;
import bo.prollajta.citas.mensajeria.Correos;
import java.time.Clock;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** Cambia el refresh token en cada uso y detecta si alguien usa uno robado (USR-02). */
@Service
public class RenovarSesion {

    private final Transacciones transacciones;
    private final UsuarioRepositorio usuarios;
    private final MembresiaRepositorio membresias;
    private final SesionRepositorio sesiones;
    private final SesionTokenRepositorio tokens;
    private final EmisorTokens emisor;
    private final EstadoAcceso estadoAcceso;
    private final Auditoria auditoria;
    private final Correos correos;
    private final Clock reloj;

    RenovarSesion(Transacciones transacciones, UsuarioRepositorio usuarios, MembresiaRepositorio membresias,
            SesionRepositorio sesiones, SesionTokenRepositorio tokens, EmisorTokens emisor, EstadoAcceso estadoAcceso,
            Auditoria auditoria, Correos correos, Clock reloj) {
        this.transacciones = transacciones;
        this.usuarios = usuarios;
        this.membresias = membresias;
        this.sesiones = sesiones;
        this.tokens = tokens;
        this.emisor = emisor;
        this.estadoAcceso = estadoAcceso;
        this.auditoria = auditoria;
        this.correos = correos;
        this.reloj = reloj;
    }

    /**
     * @param organizacionId clínica que muestra la pestaña que renueva. Sin ella, dos pestañas en clínicas distintas
     *     terminarían en la misma sin que el usuario lo note.
     */
    public SesionAbierta ejecutar(String refreshToken, UUID organizacionId) {
        byte[] hash = new SecretoAleatorio(refreshToken).hash();
        Rotacion rotacion = transacciones.en(Contexto.soloUsuario(null), () -> rotar(hash))
                .orElseThrow(ErrorNegocio::sesionVencida);
        var contexto = Contexto.soloUsuario(rotacion.usuarioId());
        if (rotacion.reutilizado()) {
            transacciones.hacerEn(contexto, () -> avisarRobo(rotacion));
            throw ErrorNegocio.sesionVencida();
        }
        UUID buscada = organizacionId != null ? organizacionId : rotacion.organizacionId();
        AccesoEmitido acceso = transacciones.en(contexto, () -> {
            Usuario usuario = usuarios.findById(rotacion.usuarioId()).filter(Usuario::activo)
                    .orElseThrow(ErrorNegocio::sesionVencida);
            Membresia membresia = membresias.findByUsuarioId(usuario.id()).stream()
                    .filter(m -> m.activa() && m.organizacionId().equals(buscada))
                    .findFirst().orElse(null);
            return emisor.emitir(usuario.id(), rotacion.sesionId(), membresia, usuario.superadmin());
        });
        return new SesionAbierta(acceso, rotacion.nuevo().valor());
    }

    private Optional<Rotacion> rotar(byte[] hash) {
        var ahora = reloj.instant();
        Optional<Sesion> encontrada = sesiones.bloquearPorToken(hash).filter(s -> s.vigente(ahora));
        if (encontrada.isEmpty()) {
            return Optional.empty();
        }
        Sesion sesion = encontrada.get();
        SesionToken token = sesiones.token(hash);
        if (token.reutilizado(ahora)) {
            sesion.revocar(Sesion.Motivo.TOKEN_REUTILIZADO, ahora);
            estadoAcceso.olvidar(sesion.usuarioId());
            return Optional.of(new Rotacion(sesion.id(), sesion.usuarioId(), null, null));
        }
        token.rotar(ahora);
        sesion.usar(ahora);
        var nuevo = SecretoAleatorio.nuevo();
        tokens.save(new SesionToken(nuevo.hash(), sesion.id(), ahora));
        return Optional.of(new Rotacion(sesion.id(), sesion.usuarioId(), sesion.organizacionActivaId(), nuevo));
    }

    private void avisarRobo(Rotacion rotacion) {
        Usuario usuario = usuarios.findById(rotacion.usuarioId()).orElseThrow();
        auditoria.registrar("SESION_REVOCADA", "sesion", rotacion.sesionId(),
                Map.of("motivo", Sesion.Motivo.TOKEN_REUTILIZADO.name()));
        correos.enviar(new Correos.Correo(usuario.email(), "Cerramos una sesión de tu cuenta", """
                Hola, %s:

                Detectamos un uso extraño de una de tus sesiones y la cerramos por seguridad.

                Vuelve a ingresar. Si no reconoces esta actividad, cambia tu contraseña con "Olvidé mi contraseña".
                """.formatted(usuario.nombre())));
    }

    private record Rotacion(UUID sesionId, UUID usuarioId, UUID organizacionId, SecretoAleatorio nuevo) {
        boolean reutilizado() {
            return nuevo == null;
        }
    }
}
