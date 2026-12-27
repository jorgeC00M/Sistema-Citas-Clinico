package bo.prollajta.citas.profesionales.web;

import bo.prollajta.citas.compartido.Textos;
import bo.prollajta.citas.profesionales.aplicacion.Feriados;
import bo.prollajta.citas.profesionales.aplicacion.Horarios;
import bo.prollajta.citas.profesionales.dominio.Departamento;
import bo.prollajta.citas.profesionales.dominio.Excepcion.Tipo;
import bo.prollajta.citas.profesionales.web.HorariosController.ExcepcionVista;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Días en que cierra toda la clínica: feriados y cierres propios. */
@RestController
@RequestMapping("/api/v1")
class FeriadosController {

    private static final String CONFIGURAR = "@permisos.tiene('configuracion.organizacion')";

    private final Feriados feriados;
    private final Horarios horarios;

    FeriadosController(Feriados feriados, Horarios horarios) {
        this.feriados = feriados;
        this.horarios = horarios;
    }

    record FeriadoVista(int id, LocalDate fecha, String nombre, @Schema(nullable = true) Departamento departamento, boolean atiende) {}

    record Atencion(@NotNull(message = "Elige una opción.") Boolean atiende) {}

    /** @param sedeId nulo = toda la clínica */
    record CierreNuevo(@NotNull(message = "Escribe la fecha.") LocalDateTime inicio, @NotNull(message = "Escribe la fecha.") LocalDateTime fin,
            @Schema(nullable = true) UUID sedeId, @Schema(nullable = true) @Size(max = 100, message = "Usa hasta 100 letras.") String motivo) {}

    @GetMapping("/feriados")
    @PreAuthorize("@permisos.esMiembro()")
    List<FeriadoVista> feriados(@RequestParam @Min(2020) @Max(2100) int anio) {
        return feriados.del(anio).stream().map(f -> new FeriadoVista(f.id(), f.fecha(), f.nombre(), f.departamento(), f.atiende())).toList();
    }

    @PutMapping("/feriados/{id}")
    @PreAuthorize(CONFIGURAR)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void atenderFeriado(@PathVariable int id, @Valid @RequestBody Atencion d) {
        feriados.atender(id, d.atiende());
    }

    @GetMapping("/cierres")
    @PreAuthorize(CONFIGURAR)
    List<ExcepcionVista> cierres() {
        return horarios.excepciones(null).stream().map(ExcepcionVista::de).toList();
    }

    @PostMapping("/cierres")
    @PreAuthorize(CONFIGURAR)
    @ResponseStatus(HttpStatus.CREATED)
    void agregarCierre(@Valid @RequestBody CierreNuevo d) {
        horarios.agregar(null, d.sedeId(), Tipo.BLOQUEO, d.inicio(), d.fin(), Textos.opcional(d.motivo()));
    }

    @DeleteMapping("/cierres/{id}")
    @PreAuthorize(CONFIGURAR)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void quitarCierre(@PathVariable UUID id) {
        horarios.quitar(null, id);
    }
}
