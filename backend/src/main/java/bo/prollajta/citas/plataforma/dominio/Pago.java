package bo.prollajta.citas.plataforma.dominio;

import java.time.Instant;
import java.util.UUID;

/** Un pago del plan, con su comprobante, que el superadministrador confirma o rechaza (PLT-06). */
public record Pago(UUID id, String plan, Periodo periodo, int montoCentavos, Metodo metodo, String referencia,
        UUID comprobanteId, Estado estado, String motivoRechazo, Instant alertadoEn, Instant creadoEn) {

    public enum Metodo { QR, TRANSFERENCIA }

    public enum Estado { PENDIENTE, CONFIRMADO, RECHAZADO }
}
