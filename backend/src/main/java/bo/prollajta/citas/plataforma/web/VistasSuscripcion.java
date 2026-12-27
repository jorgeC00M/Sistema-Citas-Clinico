package bo.prollajta.citas.plataforma.web;

import bo.prollajta.citas.plataforma.dominio.Pago;
import bo.prollajta.citas.plataforma.dominio.Periodo;
import bo.prollajta.citas.plataforma.dominio.Suscripcion;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Respuestas que comparten la clínica y el superadministrador. */
final class VistasSuscripcion {

    private VistasSuscripcion() {}

    record SuscripcionVista(String plan, @Schema(nullable = true) Periodo periodo, Suscripcion.Estado estado,
            @Schema(nullable = true) Instant fin, @Schema(nullable = true) Instant graciaHasta) {

        static SuscripcionVista de(Suscripcion s) {
            return new SuscripcionVista(s.plan(), s.periodo(), s.estado(), s.fin(), s.graciaHasta());
        }
    }

    record PagoVista(UUID id, String plan, Periodo periodo, int montoCentavos, Pago.Metodo metodo,
            @Schema(nullable = true) String referencia, Pago.Estado estado, @Schema(nullable = true) String motivoRechazo,
            Instant creadoEn) {

        static List<PagoVista> de(List<Pago> pagos) {
            return pagos.stream().map(p -> new PagoVista(p.id(), p.plan(), p.periodo(), p.montoCentavos(), p.metodo(),
                    p.referencia(), p.estado(), p.motivoRechazo(), p.creadoEn())).toList();
        }
    }
}
