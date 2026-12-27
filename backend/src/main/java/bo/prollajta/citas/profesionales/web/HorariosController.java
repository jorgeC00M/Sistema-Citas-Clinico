package bo.prollajta.citas.profesionales.web;

import bo.prollajta.citas.compartido.Textos;
import bo.prollajta.citas.profesionales.aplicacion.Horarios;
import bo.prollajta.citas.profesionales.aplicacion.Horarios.Semanal;
import bo.prollajta.citas.profesionales.dominio.Bloque;
import bo.prollajta.citas.profesionales.dominio.Excepcion;
import bo.prollajta.citas.profesionales.dominio.Excepcion.Tipo;
import bo.prollajta.citas.profesionales.dominio.Horario;
import bo.prollajta.citas.profesionales.dominio.HorarioEfectivo.Dia;
import bo.prollajta.citas.profesionales.dominio.Modalidad;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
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

@RestController
@RequestMapping("/api/v1/profesionales/{id}")
class HorariosController {

    private static final String CONFIGURAR = "@permisos.sobre('horarios.configurar', #id)";
    private static final String BLOQUEAR = "@permisos.sobre('agenda.bloquear_horario', #id)";
    private static final String VER = "@permisos.sobre('agenda.ver', #id)";
    private static final String HORA = "([01]\\d|2[0-3]):[0-5]\\d";

    private final Horarios horarios;

    HorariosController(Horarios horarios) {
        this.horarios = horarios;
    }

    /**
     * @param dia 1 = lunes … 7 = domingo
     * @param inicio "HH:mm", hora de la sede
     * @param servicios vacío = todos los que presta
     */
    record BloqueVista(@NotNull(message = "Elige una sede.") UUID sedeId, @Min(1) @Max(7) int dia,
            @NotNull(message = "Escribe la hora.") @Pattern(regexp = HORA, message = "Escribe la hora.") String inicio,
            @NotNull(message = "Escribe la hora.") @Pattern(regexp = HORA, message = "Escribe la hora.") String fin,
            @NotNull(message = "Elige una opción.") Modalidad modalidad, @NotNull @Size(max = 100) List<UUID> servicios) {

        Bloque bloque() {
            return new Bloque(sedeId, dia, LocalTime.parse(inicio), LocalTime.parse(fin), modalidad, List.copyOf(servicios));
        }

        static BloqueVista de(Bloque b) {
            return new BloqueVista(b.sedeId(), b.dia(), b.inicio().toString(), b.fin().toString(), b.modalidad(), b.servicios());
        }
    }

    record HorarioVista(LocalDate desde, List<BloqueVista> bloques) {}

    record HorarioSemanal(LocalDate hoy, int version, List<HorarioVista> horarios) {}

    /** @param desde nulo = desde hoy */
    record EdicionHorario(@Schema(nullable = true) LocalDate desde,
            @NotNull @Size(max = 60, message = "Son demasiados horarios.") List<@Valid BloqueVista> bloques, int version) {}

    record TramoVista(String inicio, String fin, UUID sedeId, Modalidad modalidad, List<UUID> servicios) {}

    record DiaVista(LocalDate fecha, @Schema(nullable = true) String feriado, List<TramoVista> tramos) {}

    /** @param deTodos si es un cierre de la clínica: solo se cambia en Configuración */
    record ExcepcionVista(UUID id, Tipo tipo, Instant inicio, Instant fin, @Schema(nullable = true) UUID sedeId,
            @Schema(nullable = true) String motivo, boolean deTodos) {

        static ExcepcionVista de(Excepcion e) {
            return new ExcepcionVista(e.id(), e.tipo(), e.inicio(), e.fin(), e.sedeId(), e.motivo(), e.profesionalId() == null);
        }
    }

    /** @param inicio hora local de la sede, por ejemplo "2027-03-15T00:00" */
    record ExcepcionNueva(@NotNull(message = "Elige una opción.") Tipo tipo,
            @NotNull(message = "Escribe la fecha.") LocalDateTime inicio, @NotNull(message = "Escribe la fecha.") LocalDateTime fin,
            @Schema(nullable = true) UUID sedeId,
            @Schema(nullable = true) @Size(max = 100, message = "Usa hasta 100 letras.") String motivo) {}

    @GetMapping("/horario-semanal")
    @PreAuthorize(VER)
    HorarioSemanal horarioSemanal(@PathVariable UUID id) {
        return vista(horarios.semanal(id));
    }

    @PutMapping("/horario-semanal")
    @PreAuthorize(CONFIGURAR)
    HorarioSemanal cambiarHorarioSemanal(@PathVariable UUID id, @Valid @RequestBody EdicionHorario d) {
        return vista(horarios.guardar(id, d.desde(), d.bloques().stream().map(BloqueVista::bloque).toList(), d.version()));
    }

    @DeleteMapping("/horario-semanal/{desde}")
    @PreAuthorize(CONFIGURAR)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void descartarHorario(@PathVariable UUID id, @PathVariable LocalDate desde) {
        horarios.descartar(id, desde);
    }

    @GetMapping("/excepciones")
    @PreAuthorize(VER)
    List<ExcepcionVista> excepciones(@PathVariable UUID id) {
        return horarios.excepciones(id).stream().map(ExcepcionVista::de).toList();
    }

    @PostMapping("/excepciones")
    @PreAuthorize(BLOQUEAR)
    @ResponseStatus(HttpStatus.CREATED)
    void agregarExcepcion(@PathVariable UUID id, @Valid @RequestBody ExcepcionNueva d) {
        horarios.agregar(id, d.sedeId(), d.tipo(), d.inicio(), d.fin(), Textos.opcional(d.motivo()));
    }

    @DeleteMapping("/excepciones/{excepcionId}")
    @PreAuthorize(BLOQUEAR)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void quitarExcepcion(@PathVariable UUID id, @PathVariable UUID excepcionId) {
        horarios.quitar(id, excepcionId);
    }

    /** Los 7 días desde esa fecha. */
    @GetMapping("/disponibilidad-efectiva")
    @PreAuthorize(VER)
    List<DiaVista> disponibilidadEfectiva(@PathVariable UUID id, @RequestParam LocalDate desde) {
        return horarios.efectivo(id, desde).stream().map(HorariosController::vista).toList();
    }

    private static DiaVista vista(Dia d) {
        return new DiaVista(d.fecha(), d.feriado(), d.tramos().stream()
                .map(t -> new TramoVista(t.inicio().toString(), t.fin().toString(), t.sedeId(), t.modalidad(), t.servicios())).toList());
    }

    private static HorarioSemanal vista(Semanal s) {
        return new HorarioSemanal(s.hoy(), s.version(), s.horarios().stream().map(HorariosController::vista).toList());
    }

    private static HorarioVista vista(Horario h) {
        return new HorarioVista(h.desde(), h.bloques().stream().map(BloqueVista::de).toList());
    }
}
