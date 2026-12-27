package bo.prollajta.citas.profesionales.web;

import static bo.prollajta.citas.compartido.Textos.SIN_CONTROL;
import static bo.prollajta.citas.compartido.Textos.opcional;

import bo.prollajta.citas.compartido.web.Descarga;
import bo.prollajta.citas.profesionales.aplicacion.Inicio;
import bo.prollajta.citas.profesionales.aplicacion.Inicio.Pasos;
import bo.prollajta.citas.profesionales.aplicacion.MisProfesionales;
import bo.prollajta.citas.profesionales.aplicacion.MisProfesionales.Ficha;
import bo.prollajta.citas.profesionales.dominio.Profesional.Datos;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1")
class ProfesionalesController {

    private static final String GESTIONAR = "@permisos.tiene('equipo.gestionar')";
    private static final String EDITAR = "@permisos.sobre('profesionales.editar', #id)";

    private final MisProfesionales profesionales;
    private final Inicio inicio;

    ProfesionalesController(MisProfesionales profesionales, Inicio inicio) {
        this.profesionales = profesionales;
        this.inicio = inicio;
    }

    /** Son datos de su perfil público: los puede ver todo el equipo. */
    record ProfesionalVista(UUID id, String nombrePublico, @Schema(nullable = true) String titulo, List<String> especialidades,
            @Schema(nullable = true) String matricula, @Schema(nullable = true) String colegio,
            @Schema(nullable = true) String biografia, List<String> idiomas, boolean tieneFoto, String color, boolean visibleOnline,
            boolean aceptaNuevosPacientes, boolean activo, boolean preferente, boolean recibeCitas, boolean tieneUsuario, boolean soyYo,
            int version) {}

    /** @param elegir cuántos pueden seguir recibiendo citas si hay que elegir entre los activos; nulo si no hace falta */
    record ListaProfesionales(List<ProfesionalVista> profesionales, @Schema(nullable = true) Integer elegir) {}

    record EdicionProfesional(
            @NotBlank(message = "Escribe el nombre.") @Size(max = 80, message = "Usa hasta 80 letras.")
            @Pattern(regexp = SIN_CONTROL, message = "El nombre tiene símbolos no permitidos.") String nombrePublico,
            @Schema(nullable = true) @Size(max = 10, message = "Usa hasta 10 letras.")
            @Pattern(regexp = SIN_CONTROL, message = "El título tiene símbolos no permitidos.") String titulo,
            @NotEmpty(message = "Elige al menos una especialidad.") @Size(max = 5, message = "Elige hasta 5.")
            List<@Pattern(regexp = "[A-Z_]{1,40}") String> especialidades,
            @Schema(nullable = true) @Size(max = 40, message = "Usa hasta 40 letras.") String matricula,
            @Schema(nullable = true) @Size(max = 100, message = "Usa hasta 100 letras.") String colegio,
            @Schema(nullable = true) @Size(max = 600, message = "Usa hasta 600 letras.") String biografia,
            @NotNull @Size(max = 8, message = "Elige hasta 8.")
            List<@Pattern(regexp = "[^,\\p{Cntrl}<>]{1,30}", message = "Escribe los idiomas separados por comas.") String> idiomas,
            @Schema(nullable = true) @Pattern(regexp = "#[0-9a-f]{6}", message = "Elige un color.") String color,
            boolean visibleOnline, boolean aceptaNuevosPacientes, int version) {

        Datos datos() {
            return new Datos(nombrePublico.strip(), opcional(titulo), List.copyOf(especialidades), opcional(matricula),
                    opcional(colegio), opcional(biografia), idiomas.stream().map(String::strip).toList(), color, visibleOnline,
                    aceptaNuevosPacientes, version);
        }
    }

    record Preferentes(@NotNull Set<UUID> profesionales) {}

    @GetMapping("/inicio")
    @PreAuthorize("@permisos.tiene('configuracion.organizacion')")
    Pasos pasosIniciales() {
        return inicio.pasos();
    }

    @GetMapping("/profesionales")
    @PreAuthorize("@permisos.esMiembro()")
    ListaProfesionales profesionales() {
        var lista = profesionales.listar();
        var fichas = lista.fichas().stream().map(ProfesionalesController::vista).toList();
        Integer maximo = lista.limites().alBajar() != null ? lista.limites().alBajar() : lista.limites().profesionales();
        boolean sobran = maximo != null && fichas.stream().filter(ProfesionalVista::activo).count() > maximo;
        return new ListaProfesionales(fichas, sobran ? maximo : null);
    }

    @PostMapping("/profesionales")
    @PreAuthorize(GESTIONAR)
    @ResponseStatus(HttpStatus.CREATED)
    ProfesionalVista crearProfesional(@Valid @RequestBody EdicionProfesional d) {
        return vista(profesionales.agregar(d.datos()));
    }

    @PutMapping("/profesionales/preferentes")
    @PreAuthorize(GESTIONAR)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void preferirProfesionales(@Valid @RequestBody Preferentes d) {
        profesionales.preferir(d.profesionales());
    }

    @GetMapping("/profesionales/{id}")
    @PreAuthorize("@permisos.esMiembro()")
    ProfesionalVista profesional(@PathVariable UUID id) {
        return vista(profesionales.ver(id));
    }

    @PutMapping("/profesionales/{id}")
    @PreAuthorize(EDITAR)
    ProfesionalVista cambiarProfesional(@PathVariable UUID id, @Valid @RequestBody EdicionProfesional d) {
        return vista(profesionales.cambiar(id, d.datos()));
    }

    @PostMapping("/profesionales/{id}/desactivar")
    @PreAuthorize(GESTIONAR)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void desactivarProfesional(@PathVariable UUID id) {
        profesionales.desactivar(id);
    }

    @PostMapping("/profesionales/{id}/activar")
    @PreAuthorize(GESTIONAR)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void activarProfesional(@PathVariable UUID id) {
        profesionales.activar(id);
    }

    @GetMapping("/profesionales/{id}/foto")
    @PreAuthorize("@permisos.esMiembro()")
    ResponseEntity<byte[]> foto(@PathVariable UUID id) {
        return Descarga.de(profesionales.foto(id));
    }

    @PutMapping(value = "/profesionales/{id}/foto", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize(EDITAR)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void cambiarFoto(@PathVariable UUID id, @RequestPart MultipartFile archivo) {
        profesionales.cambiarFoto(id, Descarga.bytes(archivo));
    }

    @DeleteMapping("/profesionales/{id}/foto")
    @PreAuthorize(EDITAR)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void quitarFoto(@PathVariable UUID id) {
        profesionales.quitarFoto(id);
    }

    private static ProfesionalVista vista(Ficha f) {
        var p = f.profesional();
        return new ProfesionalVista(p.id(), p.nombrePublico(), p.titulo(), p.especialidades(), p.matricula(), p.colegio(), p.biografia(),
                p.idiomas(), p.fotoId() != null, p.color(), p.visibleOnline(), p.aceptaNuevosPacientes(), p.activo(), p.preferente(),
                f.recibeCitas(), p.usuarioId() != null, f.soyYo(), p.version());
    }
}
