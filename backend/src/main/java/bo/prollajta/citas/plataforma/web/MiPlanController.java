package bo.prollajta.citas.plataforma.web;

import bo.prollajta.citas.compartido.Textos;
import bo.prollajta.citas.compartido.web.Descarga;
import bo.prollajta.citas.plataforma.aplicacion.MiPlan;
import bo.prollajta.citas.plataforma.dominio.Uso;
import bo.prollajta.citas.plataforma.dominio.Pago;
import bo.prollajta.citas.plataforma.dominio.Periodo;
import bo.prollajta.citas.plataforma.dominio.Plan;
import bo.prollajta.citas.plataforma.web.VistasSuscripcion.PagoVista;
import bo.prollajta.citas.plataforma.web.VistasSuscripcion.SuscripcionVista;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@RestController
@RequestMapping("/api/v1/suscripcion")
@PreAuthorize("@permisos.tiene('plan.gestionar')")
class MiPlanController {

    private final MiPlan plan;

    MiPlanController(MiPlan plan) {
        this.plan = plan;
    }

    record PlanVista(String codigo, String nombre, int precioMensualCentavos, @Schema(nullable = true) Integer precioAnualCentavos,
            @Schema(nullable = true) Integer maxProfesionales, @Schema(nullable = true) Integer maxSedes,
            @Schema(nullable = true) Integer maxCitasMes, @Schema(nullable = true) Integer maxWhatsappMes) {

        static PlanVista de(Plan p) {
            return new PlanVista(p.codigo(), p.nombre(), p.precioMensualCentavos(), p.precioAnualCentavos(),
                    p.maxProfesionales(), p.maxSedes(), p.maxCitasMes(), p.maxWhatsappMes());
        }
    }

    record MiSuscripcion(SuscripcionVista suscripcion, List<PlanVista> planes, Uso uso, List<PagoVista> pagos, String instrucciones) {}

    record PagoNuevo(@NotBlank(message = "Elige un plan.") String plan, @NotNull(message = "Elige un periodo.") Periodo periodo,
            @NotNull(message = "Elige cómo pagaste.") Pago.Metodo metodo,
            @Schema(nullable = true) @Size(max = 60, message = "Usa hasta 60 caracteres.") String referencia) {}

    @GetMapping
    MiSuscripcion miSuscripcion() {
        var v = plan.ver();
        return new MiSuscripcion(SuscripcionVista.de(v.suscripcion()), v.planes().stream().map(PlanVista::de).toList(), v.uso(),
                PagoVista.de(v.pagos()), v.instrucciones());
    }

    @PostMapping(value = "/pagos", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    void registrarPago(@Valid @RequestPart PagoNuevo datos, @RequestPart MultipartFile archivo) {
        plan.registrarPago(datos.plan(), datos.periodo(), datos.metodo(), Textos.opcional(datos.referencia()), Descarga.bytes(archivo));
    }
}
