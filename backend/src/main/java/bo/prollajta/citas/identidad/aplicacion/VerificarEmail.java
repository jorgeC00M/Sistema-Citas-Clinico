package bo.prollajta.citas.identidad.aplicacion;

import bo.prollajta.citas.auditoria.Auditoria;
import bo.prollajta.citas.compartido.contexto.Contexto;
import bo.prollajta.citas.compartido.contexto.Transacciones;
import bo.prollajta.citas.compartido.error.ErrorNegocio;
import bo.prollajta.citas.identidad.datos.Enlaces;
import bo.prollajta.citas.identidad.datos.Enlaces.Uso;
import bo.prollajta.citas.identidad.datos.UsuarioRepositorio;
import bo.prollajta.citas.identidad.dominio.Usuario;
import bo.prollajta.citas.mensajeria.Correos;
import java.time.Clock;
import java.time.Duration;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/** Comprueba que el correo es de quien se registró (PLT-02). El enlace vale 24 horas. */
@Service
public class VerificarEmail {

    private static final Duration VIGENCIA = Duration.ofHours(24);

    private final Transacciones transacciones;
    private final UsuarioRepositorio usuarios;
    private final Enlaces enlaces;
    private final Auditoria auditoria;
    private final Correos correos;
    private final Clock reloj;
    private final String appUrl;

    VerificarEmail(Transacciones transacciones, UsuarioRepositorio usuarios, Enlaces enlaces, Auditoria auditoria,
            Correos correos, Clock reloj, @Value("${app.url}") String appUrl) {
        this.transacciones = transacciones;
        this.usuarios = usuarios;
        this.enlaces = enlaces;
        this.auditoria = auditoria;
        this.correos = correos;
        this.reloj = reloj;
        this.appUrl = appUrl;
    }

    public void ejecutar(String token) {
        byte[] hash = new SecretoAleatorio(token).hash();
        UUID usuarioId = transacciones.en(Contexto.soloUsuario(null),
                        () -> enlaces.usuarioDe(Uso.VERIFICAR_EMAIL, hash, reloj.instant()))
                .orElseThrow(ErrorNegocio::enlaceVencido);
        transacciones.hacerEn(Contexto.soloUsuario(usuarioId), () -> {
            var usuario = usuarios.bloquear(usuarioId).orElseThrow();
            if (!enlaces.usar(Uso.VERIFICAR_EMAIL, hash, reloj.instant())) {
                throw ErrorNegocio.enlaceVencido();
            }
            usuario.verificarEmail(reloj.instant());
            auditoria.registrar("EMAIL_VERIFICADO", "usuario", usuarioId);
        });
    }

    public void reenviar(UUID usuarioId) {
        transacciones.hacerEn(Contexto.soloUsuario(usuarioId), () ->
                usuarios.findById(usuarioId).filter(u -> !u.emailVerificado()).ifPresent(this::enviar));
    }

    /** Dentro de la transacción de quien llama. */
    void enviar(Usuario usuario) {
        var secreto = SecretoAleatorio.nuevo();
        var ahora = reloj.instant();
        enlaces.crear(Uso.VERIFICAR_EMAIL, secreto.hash(), usuario.id(), ahora, ahora.plus(VIGENCIA));
        correos.enviar(new Correos.Correo(usuario.email(), "Confirma tu correo", """
                Hola, %s:

                Para confirmar que este correo es tuyo, abre este enlace en las próximas 24 horas:
                %s/verificar#%s

                Si no creaste una cuenta en ProLlajta Citas, ignora este mensaje.
                """.formatted(usuario.nombre(), appUrl, secreto.valor())));
    }
}
