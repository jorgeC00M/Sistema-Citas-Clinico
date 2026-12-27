package bo.prollajta.citas.identidad.aplicacion;

import bo.prollajta.citas.auditoria.Auditoria;
import bo.prollajta.citas.compartido.contexto.Contexto;
import bo.prollajta.citas.compartido.contexto.Transacciones;
import bo.prollajta.citas.compartido.error.ErrorNegocio;
import bo.prollajta.citas.identidad.datos.MembresiaRepositorio;
import bo.prollajta.citas.identidad.datos.SesionRepositorio;
import bo.prollajta.citas.identidad.dominio.Membresia;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** Elige la clínica activa sin volver a entrar. */
@Service
public class CambiarOrganizacion {

    private final Transacciones transacciones;
    private final MembresiaRepositorio membresias;
    private final SesionRepositorio sesiones;
    private final EmisorTokens emisor;
    private final Auditoria auditoria;

    CambiarOrganizacion(Transacciones transacciones, MembresiaRepositorio membresias, SesionRepositorio sesiones,
            EmisorTokens emisor, Auditoria auditoria) {
        this.transacciones = transacciones;
        this.membresias = membresias;
        this.sesiones = sesiones;
        this.emisor = emisor;
        this.auditoria = auditoria;
    }

    public AccesoEmitido ejecutar(UUID usuarioId, UUID sesionId, UUID organizacionId) {
        Membresia membresia = transacciones.en(Contexto.soloUsuario(usuarioId), () ->
                membresias.findByUsuarioId(usuarioId).stream()
                        .filter(m -> m.activa() && m.organizacionId().equals(organizacionId))
                        .findFirst().orElseThrow(ErrorNegocio::noEncontrado));
        transacciones.hacerEn(Contexto.de(organizacionId, usuarioId), () -> {
            sesiones.bloquear(sesionId).orElseThrow(ErrorNegocio::sesionVencida).elegir(organizacionId);
            auditoria.registrar("CLINICA_ELEGIDA", "sesion", sesionId);
        });
        return emisor.emitir(usuarioId, sesionId, membresia, false);
    }
}
