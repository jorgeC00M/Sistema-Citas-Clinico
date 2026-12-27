package bo.prollajta.citas.plataforma.web;

import bo.prollajta.citas.compartido.Textos;
import bo.prollajta.citas.compartido.web.Cursor;
import bo.prollajta.citas.compartido.web.Descarga;
import bo.prollajta.citas.plataforma.aplicacion.AdministrarClinicas;
import bo.prollajta.citas.plataforma.dominio.Fila;
import bo.prollajta.citas.plataforma.dominio.Filtro;
import bo.prollajta.citas.plataforma.dominio.Uso;
import bo.prollajta.citas.plataforma.dominio.Clinica;
import bo.prollajta.citas.plataforma.web.VistasSuscripcion.PagoVista;
import bo.prollajta.citas.plataforma.web.VistasSuscripcion.SuscripcionVista;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Panel del superadministrador. */
@RestController
@RequestMapping("/api/v1/plataforma/organizaciones")
@PreAuthorize("hasRole('SUPERADMIN')")
class ClinicasController {

    private final AdministrarClinicas administrar;

    ClinicasController(AdministrarClinicas administrar) {
        this.administrar = administrar;
    }

    record PaginaClinicas(List<Fila> datos, @Schema(nullable = true) String siguienteCursor) {}

    record DetalleClinica(UUID id, String nombre, String slug, @Schema(nullable = true) String ciudad,
            @Schema(nullable = true) String telefono, @Schema(nullable = true) String email, Clinica.Estado estado,
            @Schema(nullable = true) String motivoSuspension, Instant creadoEn, SuscripcionVista suscripcion, Uso uso,
            List<PagoVista> pagos) {}

    record Motivo(@NotBlank(message = "Escribe el motivo.") @Size(max = 300, message = "Usa hasta 300 letras.") String motivo) {}

    record Extension(@Min(value = 1, message = "Entre 1 y 90 días.") @Max(value = 90, message = "Entre 1 y 90 días.") int dias) {}

    record CambioPlan(@NotBlank(message = "Elige un plan.") String plan) {}

    @GetMapping
    PaginaClinicas listarClinicas(@RequestParam(required = false) String texto, @RequestParam(required = false) Clinica.Estado estado,
            @RequestParam(required = false) String plan, @RequestParam(required = false) String ciudad,
            @RequestParam(required = false) String especialidad, @RequestParam(defaultValue = "false") boolean conPago,
            @RequestParam(required = false) String cursor) {
        int limite = 20;
        var desde = Cursor.de(cursor);
        var filas = administrar.listar(new Filtro(Textos.opcional(texto), estado, Textos.opcional(plan), Textos.opcional(ciudad),
                Textos.opcional(especialidad), conPago, desde.creadoEn(), desde.id()), limite + 1);
        if (filas.size() <= limite) {
            return new PaginaClinicas(filas, null);
        }
        var pagina = filas.subList(0, limite);
        return new PaginaClinicas(pagina, new Cursor(pagina.getLast().creadoEn(), pagina.getLast().id()).texto());
    }

    @GetMapping("/{id}")
    DetalleClinica verClinica(@PathVariable UUID id) {
        var d = administrar.ver(id);
        var c = d.clinica();
        return new DetalleClinica(c.id(), c.nombre(), c.slug(), c.ciudad(), c.telefono(), c.email(), c.estado(),
                c.motivoSuspension(), c.creadoEn(), SuscripcionVista.de(d.suscripcion()), d.uso(), PagoVista.de(d.pagos()));
    }

    @GetMapping("/{id}/pagos/{pagoId}/comprobante")
    ResponseEntity<byte[]> comprobante(@PathVariable UUID id, @PathVariable UUID pagoId) {
        return Descarga.de(administrar.comprobante(id, pagoId));
    }

    @PostMapping("/{id}/pagos/{pagoId}/confirmar")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void confirmarPago(@PathVariable UUID id, @PathVariable UUID pagoId) {
        administrar.confirmarPago(id, pagoId);
    }

    @PostMapping("/{id}/pagos/{pagoId}/rechazar")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void rechazarPago(@PathVariable UUID id, @PathVariable UUID pagoId, @Valid @RequestBody Motivo datos) {
        administrar.rechazarPago(id, pagoId, datos.motivo().strip());
    }

    @PostMapping("/{id}/extender-prueba")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void extenderPrueba(@PathVariable UUID id, @Valid @RequestBody Extension datos) {
        administrar.extenderPrueba(id, datos.dias());
    }

    @PostMapping("/{id}/cambiar-plan")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void cambiarPlan(@PathVariable UUID id, @Valid @RequestBody CambioPlan datos) {
        administrar.cambiarPlan(id, datos.plan());
    }

    @PostMapping("/{id}/suspender")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void suspenderClinica(@PathVariable UUID id, @Valid @RequestBody Motivo datos) {
        administrar.suspender(id, datos.motivo().strip());
    }

    @PostMapping("/{id}/reactivar")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void reactivarClinica(@PathVariable UUID id) {
        administrar.reactivar(id);
    }
}
