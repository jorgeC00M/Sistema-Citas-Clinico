package bo.prollajta.citas.profesionales.web;

import static bo.prollajta.citas.compartido.Textos.opcional;

import bo.prollajta.citas.compartido.Textos;
import bo.prollajta.citas.compartido.error.ErrorNegocio;
import bo.prollajta.citas.profesionales.aplicacion.MisSedes;
import bo.prollajta.citas.profesionales.dominio.Departamento;
import bo.prollajta.citas.profesionales.dominio.Sede;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/sedes")
class SedesController {

    private static final String CONFIGURAR = "@permisos.tiene('configuracion.organizacion')";

    private final MisSedes sedes;

    SedesController(MisSedes sedes) {
        this.sedes = sedes;
    }

    record SedeVista(UUID id, String nombre, @Schema(nullable = true) String direccion, @Schema(nullable = true) String referencia,
            String ciudad, @Schema(nullable = true) Departamento departamento, @Schema(nullable = true) BigDecimal latitud,
            @Schema(nullable = true) BigDecimal longitud, @Schema(nullable = true) String telefono,
            @Schema(nullable = true) String whatsapp, @Schema(nullable = true) String instruccionesLlegada, boolean activa, int version) {}

    record EdicionSede(
            @NotBlank(message = "Escribe el nombre.") @Size(max = 80, message = "Usa hasta 80 letras.") String nombre,
            @NotBlank(message = "Escribe la dirección.") @Size(max = 200, message = "Usa hasta 200 letras.") String direccion,
            @Schema(nullable = true) @Size(max = 200, message = "Usa hasta 200 letras.") String referencia,
            @NotBlank(message = "Escribe la ciudad.") @Size(max = 60, message = "Usa hasta 60 letras.") String ciudad,
            @Schema(nullable = true) Departamento departamento,
            @Schema(nullable = true) @DecimalMin(value = "-90", message = "Marca el lugar en el mapa.") @DecimalMax(value = "90", message = "Marca el lugar en el mapa.") BigDecimal latitud,
            @Schema(nullable = true) @DecimalMin(value = "-180", message = "Marca el lugar en el mapa.") @DecimalMax(value = "180", message = "Marca el lugar en el mapa.") BigDecimal longitud,
            @Schema(nullable = true) @Size(max = 30, message = "El teléfono es muy largo.") String telefono,
            @Schema(nullable = true) @Size(max = 30, message = "El teléfono es muy largo.") String whatsapp,
            @Schema(nullable = true) @Size(max = 500, message = "Usa hasta 500 letras.") String instruccionesLlegada, int version) {

        Sede sede() {
            if ((latitud == null) != (longitud == null)) {
                throw ErrorNegocio.campo("latitud", "Marca el lugar en el mapa.");
            }
            return new Sede(null, nombre.strip(), direccion.strip(), opcional(referencia), ciudad.strip(), departamento, seis(latitud),
                    seis(longitud), numero("telefono", telefono), numero("whatsapp", whatsapp), null, opcional(instruccionesLlegada),
                    true, version);
        }

        private static BigDecimal seis(BigDecimal grados) {
            return grados == null ? null : grados.setScale(6, RoundingMode.HALF_UP);
        }

        private static String numero(String campo, String escrito) {
            return opcional(escrito) == null ? null : Textos.telefono(campo, escrito);
        }
    }

    @GetMapping
    @PreAuthorize("@permisos.esMiembro()")
    List<SedeVista> sedes() {
        return sedes.todas().stream().map(SedesController::vista).toList();
    }

    @PostMapping
    @PreAuthorize(CONFIGURAR)
    @ResponseStatus(HttpStatus.CREATED)
    SedeVista crearSede(@Valid @RequestBody EdicionSede d) {
        return vista(sedes.crear(d.sede()));
    }

    @PutMapping("/{id}")
    @PreAuthorize(CONFIGURAR)
    SedeVista cambiarSede(@PathVariable UUID id, @Valid @RequestBody EdicionSede d) {
        return vista(sedes.cambiar(id, d.sede()));
    }

    @PostMapping("/{id}/desactivar")
    @PreAuthorize(CONFIGURAR)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void desactivarSede(@PathVariable UUID id) {
        sedes.desactivar(id);
    }

    @PostMapping("/{id}/activar")
    @PreAuthorize(CONFIGURAR)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void activarSede(@PathVariable UUID id) {
        sedes.activar(id);
    }

    private static SedeVista vista(Sede s) {
        return new SedeVista(s.id(), s.nombre(), s.direccion(), s.referencia(), s.ciudad(), s.departamento(), s.latitud(),
                s.longitud(), s.telefono(), s.whatsapp(), s.instruccionesLlegada(), s.activa(), s.version());
    }
}
