package bo.prollajta.citas.identidad.aplicacion;

import bo.prollajta.citas.compartido.contexto.Contexto;
import bo.prollajta.citas.compartido.contexto.Transacciones;
import bo.prollajta.citas.identidad.datos.SesionRepositorio;
import bo.prollajta.citas.identidad.dominio.Sesion;
import java.time.Clock;
import org.springframework.stereotype.Service;

@Service
public class CerrarSesion {

    private final Transacciones transacciones;
    private final SesionRepositorio sesiones;
    private final EstadoAcceso estadoAcceso;
    private final Clock reloj;

    CerrarSesion(Transacciones transacciones, SesionRepositorio sesiones, EstadoAcceso estadoAcceso, Clock reloj) {
        this.transacciones = transacciones;
        this.sesiones = sesiones;
        this.estadoAcceso = estadoAcceso;
        this.reloj = reloj;
    }

    public void ejecutar(String refreshToken) {
        byte[] hash = new SecretoAleatorio(refreshToken).hash();
        transacciones.hacerEn(Contexto.soloUsuario(null), () -> sesiones.bloquearPorToken(hash).ifPresent(sesion -> {
            sesion.revocar(Sesion.Motivo.SALIDA, reloj.instant());
            estadoAcceso.olvidar(sesion.usuarioId());
        }));
    }
}
