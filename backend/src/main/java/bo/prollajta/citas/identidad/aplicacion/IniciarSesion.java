package bo.prollajta.citas.identidad.aplicacion;

import bo.prollajta.citas.auditoria.Auditoria;
import bo.prollajta.citas.compartido.contexto.Contexto;
import bo.prollajta.citas.compartido.contexto.Transacciones;
import bo.prollajta.citas.compartido.error.ErrorNegocio;
import bo.prollajta.citas.compartido.web.DatosPeticion;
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
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

/** Login con email y contraseña (USR-01) y bloqueo tras 5 fallos (USR-04). */
@Service
public class IniciarSesion {

    private final Transacciones transacciones;
    private final UsuarioRepositorio usuarios;
    private final MembresiaRepositorio membresias;
    private final SesionRepositorio sesiones;
    private final SesionTokenRepositorio tokens;
    private final Contrasenas contrasenas;
    private final EmisorTokens emisor;
    private final EstadoAcceso estadoAcceso;
    private final Auditoria auditoria;
    private final Correos correos;
    private final Clock reloj;

    IniciarSesion(Transacciones transacciones, UsuarioRepositorio usuarios, MembresiaRepositorio membresias,
            SesionRepositorio sesiones, SesionTokenRepositorio tokens, Contrasenas contrasenas, EmisorTokens emisor,
            EstadoAcceso estadoAcceso, Auditoria auditoria, Correos correos, Clock reloj) {
        this.transacciones = transacciones;
        this.usuarios = usuarios;
        this.membresias = membresias;
        this.sesiones = sesiones;
        this.tokens = tokens;
        this.contrasenas = contrasenas;
        this.emisor = emisor;
        this.estadoAcceso = estadoAcceso;
        this.auditoria = auditoria;
        this.correos = correos;
        this.reloj = reloj;
    }

    public SesionAbierta ejecutar(String email, String password) {
        Optional<Usuario> encontrado = usuarios.porEmail(email);
        String hash = encontrado.map(Usuario::passwordHash).orElse(null);
        // Fuera de una transacción: es lento a propósito y retendría una conexión.
        boolean coincide = contrasenas.coincide(password, hash);
        if (encontrado.isEmpty()) {
            throw rechazo();
        }
        var usuarioId = encontrado.get().id();
        if (!coincide) {
            transacciones.hacerEn(Contexto.soloUsuario(usuarioId), () -> registrarFallo(encontrado.get()));
            throw rechazo();
        }
        List<Membresia> activas = transacciones.en(Contexto.soloUsuario(usuarioId), () ->
                membresias.findByUsuarioId(usuarioId).stream().filter(Membresia::activa).toList());
        Membresia unica = activas.size() == 1 ? activas.getFirst() : null;
        var contexto = Contexto.de(unica == null ? null : unica.organizacionId(), usuarioId);
        return transacciones.en(contexto, () -> abrir(usuarioId, hash, unica)).orElseThrow(IniciarSesion::rechazo);
    }

    private Optional<SesionAbierta> abrir(UUID usuarioId, String hashVerificado, Membresia membresia) {
        var ahora = reloj.instant();
        Usuario usuario = usuarios.bloquear(usuarioId).orElseThrow();
        // Se revisa con la fila bloqueada: pudo bloquearse o cambiar de contraseña mientras se comprobaba.
        if (!usuario.puedeEntrar(ahora) || !Objects.equals(usuario.passwordHash(), hashVerificado)) {
            return Optional.empty();
        }
        usuario.registrarAcceso(ahora);
        var peticion = DatosPeticion.actual();
        var organizacionId = membresia == null ? null : membresia.organizacionId();
        Sesion sesion = sesiones.save(new Sesion(usuarioId, organizacionId, peticion.ip(), peticion.userAgent(), ahora));
        var refresh = SecretoAleatorio.nuevo();
        tokens.save(new SesionToken(refresh.hash(), sesion.id(), ahora));
        auditoria.registrar("INICIO_SESION", "sesion", sesion.id());
        estadoAcceso.olvidar(usuarioId);
        return Optional.of(new SesionAbierta(emisor.emitir(usuarioId, sesion.id(), membresia, usuario.superadmin()), refresh.valor()));
    }

    private void registrarFallo(Usuario leido) {
        var ahora = reloj.instant();
        Usuario usuario = usuarios.bloquear(leido.id()).orElseThrow();
        if (!usuario.puedeEntrar(ahora)) {
            return;
        }
        boolean bloqueada = usuario.registrarFallo(ahora);
        auditoria.registrar(bloqueada ? "CUENTA_BLOQUEADA" : "INICIO_SESION_FALLIDO", "usuario", usuario.id());
        if (bloqueada) {
            correos.enviar(new Correos.Correo(usuario.email(), "Bloqueamos tu cuenta por 15 minutos", """
                    Hola, %s:

                    Hubo 5 intentos fallidos de entrar a tu cuenta, así que la bloqueamos durante 15 minutos.

                    Si fuiste tú, espera y vuelve a intentar. Si no, usa "Olvidé mi contraseña" para cambiarla.
                    """.formatted(usuario.nombre())));
        }
    }

    /** El mismo mensaje en todos los casos: no revela si la cuenta existe o está bloqueada. */
    private static ErrorNegocio rechazo() {
        return new ErrorNegocio(HttpStatus.UNAUTHORIZED, "CREDENCIALES_INVALIDAS",
                "El correo o la contraseña no son correctos. Después de 5 intentos, la cuenta se bloquea 15 minutos.");
    }
}
