package bo.prollajta.citas.identidad.aplicacion;

import bo.prollajta.citas.auditoria.Auditoria;
import bo.prollajta.citas.compartido.contexto.Contexto;
import bo.prollajta.citas.compartido.contexto.Transacciones;
import bo.prollajta.citas.compartido.error.ErrorNegocio;
import bo.prollajta.citas.identidad.datos.Recuperaciones;
import bo.prollajta.citas.identidad.datos.SesionRepositorio;
import bo.prollajta.citas.identidad.datos.UsuarioRepositorio;
import bo.prollajta.citas.identidad.dominio.Sesion;
import java.time.Clock;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

/** Cambia la contraseña con el enlace del correo y cierra todas las sesiones (USR-05). */
@Service
public class RestablecerPassword {

    private final Transacciones transacciones;
    private final UsuarioRepositorio usuarios;
    private final SesionRepositorio sesiones;
    private final Recuperaciones recuperaciones;
    private final Contrasenas contrasenas;
    private final EstadoAcceso estadoAcceso;
    private final Auditoria auditoria;
    private final Clock reloj;

    RestablecerPassword(Transacciones transacciones, UsuarioRepositorio usuarios, SesionRepositorio sesiones,
            Recuperaciones recuperaciones, Contrasenas contrasenas, EstadoAcceso estadoAcceso, Auditoria auditoria, Clock reloj) {
        this.transacciones = transacciones;
        this.usuarios = usuarios;
        this.sesiones = sesiones;
        this.recuperaciones = recuperaciones;
        this.contrasenas = contrasenas;
        this.estadoAcceso = estadoAcceso;
        this.auditoria = auditoria;
        this.reloj = reloj;
    }

    public void ejecutar(String token, String password) {
        byte[] hashToken = new SecretoAleatorio(token).hash();
        UUID usuarioId = transacciones.en(Contexto.soloUsuario(null),
                        () -> recuperaciones.usuarioDe(hashToken, reloj.instant()))
                .orElseThrow(RestablecerPassword::enlaceVencido);
        String hashPassword = contrasenas.codificar(password);
        transacciones.hacerEn(Contexto.soloUsuario(usuarioId), () -> {
            var ahora = reloj.instant();
            // Primero el usuario, igual que el login: así un login simultáneo no deja abierta una sesión anterior.
            var usuario = usuarios.bloquear(usuarioId).orElseThrow();
            if (!recuperaciones.usar(hashToken, ahora)) {
                throw enlaceVencido();
            }
            usuario.cambiarPassword(hashPassword);
            sesiones.bloquearAbiertas(usuarioId).forEach(s -> s.revocar(Sesion.Motivo.CAMBIO_PASSWORD, ahora));
            auditoria.registrar("PASSWORD_CAMBIADA", "usuario", usuarioId);
            estadoAcceso.olvidar(usuarioId);
        });
    }

    private static ErrorNegocio enlaceVencido() {
        return new ErrorNegocio(HttpStatus.UNPROCESSABLE_CONTENT, "ENLACE_VENCIDO",
                "El enlace ya se usó o venció. Pide uno nuevo.");
    }
}
