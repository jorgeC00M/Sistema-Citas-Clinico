package bo.prollajta.citas.identidad.aplicacion;

import bo.prollajta.citas.auditoria.Auditoria;
import bo.prollajta.citas.compartido.contexto.Contexto;
import bo.prollajta.citas.compartido.contexto.Transacciones;
import bo.prollajta.citas.identidad.datos.Recuperaciones;
import bo.prollajta.citas.identidad.datos.UsuarioRepositorio;
import bo.prollajta.citas.identidad.dominio.Usuario;
import bo.prollajta.citas.mensajeria.Correos;
import java.time.Clock;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/** Envía el enlace para cambiar la contraseña: un solo uso, 30 minutos (USR-05). */
@Service
public class SolicitarRecuperacion {

    private static final Logger log = LoggerFactory.getLogger(SolicitarRecuperacion.class);
    static final Duration VIGENCIA = Duration.ofMinutes(30);

    private final Transacciones transacciones;
    private final UsuarioRepositorio usuarios;
    private final Recuperaciones recuperaciones;
    private final Auditoria auditoria;
    private final Correos correos;
    private final Clock reloj;
    private final String appUrl;

    SolicitarRecuperacion(Transacciones transacciones, UsuarioRepositorio usuarios, Recuperaciones recuperaciones,
            Auditoria auditoria, Correos correos, Clock reloj, @Value("${app.url}") String appUrl) {
        this.transacciones = transacciones;
        this.usuarios = usuarios;
        this.recuperaciones = recuperaciones;
        this.auditoria = auditoria;
        this.correos = correos;
        this.reloj = reloj;
        this.appUrl = appUrl;
    }

    /** Trabaja en otro hilo: la respuesta es igual y tarda lo mismo exista o no la cuenta. */
    public void ejecutar(String email) {
        Thread.ofVirtual().name("recuperacion").start(() -> {
            try {
                usuarios.porEmail(email).filter(Usuario::activo).ifPresent(this::enviarEnlace);
            } catch (RuntimeException e) {
                log.error("No se pudo preparar una recuperación de contraseña: {}", e.getClass().getSimpleName());
            }
        });
    }

    private void enviarEnlace(Usuario usuario) {
        var secreto = SecretoAleatorio.nuevo();
        transacciones.hacerEn(Contexto.soloUsuario(usuario.id()), () -> {
            var ahora = reloj.instant();
            recuperaciones.crear(secreto.hash(), usuario.id(), ahora, ahora.plus(VIGENCIA));
            auditoria.registrar("RECUPERACION_SOLICITADA", "usuario", usuario.id());
            // El código va después de "#": el navegador no lo envía al servidor y no queda en los logs.
            correos.enviar(new Correos.Correo(usuario.email(), "Cambia tu contraseña", """
                    Hola, %s:

                    Para elegir una contraseña nueva, abre este enlace en los próximos 30 minutos:

                    %s/restablecer#%s

                    Si no lo pediste, ignora este mensaje: tu contraseña sigue igual.
                    """.formatted(usuario.nombre(), appUrl, secreto.valor())));
        });
    }
}
