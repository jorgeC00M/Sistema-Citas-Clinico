package bo.prollajta.citas.profesionales.web;

import static bo.prollajta.citas.compartido.Textos.opcional;

import bo.prollajta.citas.profesionales.aplicacion.MisServicios;
import bo.prollajta.citas.profesionales.dominio.Modalidad;
import bo.prollajta.citas.profesionales.dominio.Servicio;
import bo.prollajta.citas.profesionales.dominio.Servicio.Plantilla;
import bo.prollajta.citas.profesionales.dominio.Servicio.Prestacion;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Set;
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
@RequestMapping("/api/v1")
class ServiciosController {

    private static final String GESTIONAR = "@permisos.tiene('servicios.gestionar')";
    private static final int CIEN_MIL_BS = 10_000_000;

    private final MisServicios servicios;

    ServiciosController(MisServicios servicios) {
        this.servicios = servicios;
    }

    /** @param profesionales quiénes lo prestan */
    record ServicioVista(UUID id, String nombre, @Schema(nullable = true) String descripcion, @Schema(nullable = true) String categoria,
            @Schema(nullable = true) String especialidad, int duracionMin, int bufferAntesMin, int bufferDespuesMin,
            @Schema(nullable = true) Integer precioCentavos, boolean mostrarPrecio, Modalidad modalidad, boolean visibleOnline,
            @Schema(nullable = true) Boolean requiereAprobacion, boolean soloPacientesExistentes,
            @Schema(nullable = true) String instruccionesPrevias, boolean nombreSensible, boolean activo, List<UUID> profesionales,
            int version) {}

    record EdicionServicio(
            @NotBlank(message = "Escribe el nombre.") @Size(max = 80, message = "Usa hasta 80 letras.") String nombre,
            @Schema(nullable = true) @Size(max = 500, message = "Usa hasta 500 letras.") String descripcion,
            @Schema(nullable = true) @Size(max = 40, message = "Usa hasta 40 letras.") String categoria,
            @Schema(nullable = true) @Pattern(regexp = "[A-Z_]{1,40}") String especialidad,
            @Min(value = 5, message = "Usa entre 5 y 480 minutos.") @Max(value = 480, message = "Usa entre 5 y 480 minutos.") int duracionMin,
            @Min(value = 0, message = "Usa entre 0 y 120 minutos.") @Max(value = 120, message = "Usa entre 0 y 120 minutos.") int bufferAntesMin,
            @Min(value = 0, message = "Usa entre 0 y 120 minutos.") @Max(value = 120, message = "Usa entre 0 y 120 minutos.") int bufferDespuesMin,
            @Schema(nullable = true) @Min(value = 0, message = "Revisa el precio.") @Max(value = CIEN_MIL_BS, message = "Revisa el precio.") Integer precioCentavos,
            boolean mostrarPrecio, @NotNull(message = "Elige una opción.") Modalidad modalidad, boolean visibleOnline,
            @Schema(nullable = true) Boolean requiereAprobacion, boolean soloPacientesExistentes,
            @Schema(nullable = true) @Size(max = 500, message = "Usa hasta 500 letras.") String instruccionesPrevias,
            boolean nombreSensible, int version) {

        Servicio servicio() {
            return new Servicio(null, nombre.strip(), opcional(descripcion), opcional(categoria), opcional(especialidad), duracionMin,
                    bufferAntesMin, bufferDespuesMin, precioCentavos, mostrarPrecio, modalidad, visibleOnline, requiereAprobacion,
                    soloPacientesExistentes, opcional(instruccionesPrevias), nombreSensible, true, version);
        }
    }

    record ServicioNuevo(@NotNull @Valid EdicionServicio servicio, @NotNull Set<UUID> profesionales) {}

    record DesdePlantillas(@NotEmpty(message = "Elige al menos un servicio.") Set<Integer> plantillas, @NotNull Set<UUID> profesionales) {}

    /** @param duracionMin nulo = la del servicio; igual el precio */
    record PrestacionVista(@NotNull UUID servicioId,
            @Schema(nullable = true) @Min(value = 5, message = "Usa entre 5 y 480 minutos.") @Max(value = 480, message = "Usa entre 5 y 480 minutos.") Integer duracionMin,
            @Schema(nullable = true) @Min(value = 0, message = "Revisa el precio.") @Max(value = CIEN_MIL_BS, message = "Revisa el precio.") Integer precioCentavos) {}

    record Prestaciones(@NotNull @Size(max = 200) List<@Valid PrestacionVista> servicios) {}

    @GetMapping("/servicios")
    @PreAuthorize("@permisos.esMiembro()")
    List<ServicioVista> servicios() {
        var lista = servicios.listar();
        return lista.servicios().stream().map(s -> vista(s, lista.prestaciones())).toList();
    }

    @GetMapping("/servicios/plantillas")
    @PreAuthorize(GESTIONAR)
    List<Plantilla> plantillas() {
        return servicios.plantillas();
    }

    @PostMapping("/servicios")
    @PreAuthorize(GESTIONAR)
    @ResponseStatus(HttpStatus.CREATED)
    void crearServicio(@Valid @RequestBody ServicioNuevo d) {
        servicios.crear(d.servicio().servicio(), d.profesionales());
    }

    @PostMapping("/servicios/desde-plantillas")
    @PreAuthorize(GESTIONAR)
    @ResponseStatus(HttpStatus.CREATED)
    void crearDesdePlantillas(@Valid @RequestBody DesdePlantillas d) {
        servicios.crearDesdePlantillas(d.plantillas(), d.profesionales());
    }

    @PutMapping("/servicios/{id}")
    @PreAuthorize(GESTIONAR)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void cambiarServicio(@PathVariable UUID id, @Valid @RequestBody EdicionServicio d) {
        servicios.cambiar(id, d.servicio());
    }

    @PostMapping("/servicios/{id}/desactivar")
    @PreAuthorize(GESTIONAR)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void desactivarServicio(@PathVariable UUID id) {
        servicios.activar(id, false);
    }

    @PostMapping("/servicios/{id}/activar")
    @PreAuthorize(GESTIONAR)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void activarServicio(@PathVariable UUID id) {
        servicios.activar(id, true);
    }

    @GetMapping("/profesionales/{id}/servicios")
    @PreAuthorize("@permisos.esMiembro()")
    Prestaciones serviciosDeProfesional(@PathVariable UUID id) {
        return new Prestaciones(servicios.deProfesional(id).stream()
                .map(p -> new PrestacionVista(p.servicioId(), p.duracionMin(), p.precioCentavos())).toList());
    }

    @PutMapping("/profesionales/{id}/servicios")
    @PreAuthorize(GESTIONAR)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void cambiarServiciosDeProfesional(@PathVariable UUID id, @Valid @RequestBody Prestaciones d) {
        servicios.cambiarDeProfesional(id, d.servicios().stream()
                .map(p -> new Prestacion(p.servicioId(), id, p.duracionMin(), p.precioCentavos())).toList());
    }

    private static ServicioVista vista(Servicio s, List<Prestacion> prestaciones) {
        return new ServicioVista(s.id(), s.nombre(), s.descripcion(), s.categoria(), s.especialidad(), s.duracionMin(),
                s.bufferAntesMin(), s.bufferDespuesMin(), s.precioCentavos(), s.mostrarPrecio(), s.modalidad(), s.visibleOnline(),
                s.requiereAprobacion(), s.soloPacientesExistentes(), s.instruccionesPrevias(), s.nombreSensible(), s.activo(),
                prestaciones.stream().filter(p -> p.servicioId().equals(s.id())).map(Prestacion::profesionalId).toList(), s.version());
    }
}
