package bo.prollajta.citas.plataforma.web;

import static bo.prollajta.citas.compartido.Textos.SIN_CONTROL;

import bo.prollajta.citas.compartido.Textos;
import bo.prollajta.citas.compartido.error.ErrorNegocio;
import bo.prollajta.citas.compartido.web.Descarga;
import bo.prollajta.citas.plataforma.Organizaciones.Tipo;
import bo.prollajta.citas.plataforma.aplicacion.MiClinica;
import bo.prollajta.citas.plataforma.aplicacion.MiClinica.Datos;
import bo.prollajta.citas.plataforma.dominio.Clinica;
import bo.prollajta.citas.plataforma.dominio.Clinica.Modulo;
import bo.prollajta.citas.plataforma.dominio.Clinica.Perfil;
import bo.prollajta.citas.plataforma.dominio.DireccionWeb;
import bo.prollajta.citas.plataforma.dominio.Reglas;
import bo.prollajta.citas.plataforma.dominio.Suscripcion;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/organizacion")
class MiClinicaController {

    private static final String CONFIGURAR = "@permisos.tiene('configuracion.organizacion')";
    private static final int DOS_SEMANAS = 20_160;

    private final MiClinica clinica;

    MiClinicaController(MiClinica clinica) {
        this.clinica = clinica;
    }

    record SituacionClinica(Clinica.Estado estado, boolean datosCompletos, Suscripcion.Estado suscripcion,
            @Schema(nullable = true) Instant vence, List<String> funciones, List<Modulo> modulos) {}

    record DatosClinica(String nombre, Tipo tipo, Perfil perfil, @Schema(nullable = true) String especialidad,
            @Schema(nullable = true) String ciudad, @Schema(nullable = true) String telefono,
            @Schema(nullable = true) String email, @Schema(nullable = true) String nit,
            @Schema(nullable = true) String razonSocial, List<Modulo> modulos, boolean tieneLogo, String slug,
            @Schema(nullable = true) Instant slugEditableDesde, int version) {}

    record EdicionClinica(
            @NotBlank(message = "Escribe el nombre.") @Size(max = 80, message = "Usa hasta 80 letras.")
            @Pattern(regexp = SIN_CONTROL, message = "El nombre tiene símbolos no permitidos.") String nombre,
            @NotNull(message = "Elige una opción.") Tipo tipo,
            @NotNull(message = "Elige una opción.") Perfil perfil,
            @NotBlank(message = "Elige una especialidad.") String especialidad,
            @NotBlank(message = "Escribe la ciudad.") @Size(max = 60, message = "Usa hasta 60 letras.")
            @Pattern(regexp = SIN_CONTROL, message = "La ciudad tiene símbolos no permitidos.") String ciudad,
            @NotBlank(message = "Escribe un teléfono.") @Size(max = 30, message = "El teléfono es muy largo.") String telefono,
            @NotBlank(message = "Escribe un correo.") @Email(message = "El correo no es válido.")
            @Size(max = 254, message = "El correo es muy largo.") String email,
            @Schema(nullable = true) @Pattern(regexp = "\\s*[0-9]{0,15}\\s*", message = "El NIT lleva solo números.") String nit,
            @Schema(nullable = true) @Size(max = 120, message = "Usa hasta 120 letras.") String razonSocial,
            @NotNull List<Modulo> modulos, int version) {}

    record Direccion(@NotNull(message = "Escribe la dirección.") @Size(min = 3, max = DireccionWeb.MAXIMO, message = "Usa entre 3 y 60 caracteres.")
            @Pattern(regexp = DireccionWeb.FORMATO, message = "Usa solo minúsculas, números y guiones.") String slug) {}

    record EdicionReglas(boolean reservaOnlineActiva,
            @Min(value = 0, message = "Usa un número entre 0 y 20160.") @Max(value = DOS_SEMANAS, message = "Usa un número entre 0 y 20160.") int anticipacionMinimaMin,
            @Min(value = 1, message = "Usa un número entre 1 y 365.") @Max(value = 365, message = "Usa un número entre 1 y 365.") int anticipacionMaximaDias,
            @Schema(allowableValues = {"5", "10", "15", "20", "30", "60"}) int intervaloSlotsMin,
            boolean requiereAprobacion,
            @Min(value = 1, message = "Usa un número entre 1 y 72.") @Max(value = 72, message = "Usa un número entre 1 y 72.") int respuestaSolicitudHoras,
            @Min(value = 1, message = "Usa un número entre 1 y 48.") @Max(value = 48, message = "Usa un número entre 1 y 48.") int respuestaMinimaAntesHoras,
            @Min(value = 0, message = "Usa un número entre 0 y 168.") @Max(value = 168, message = "Usa un número entre 0 y 168.") int cancelacionMinimaHoras,
            @Min(value = 0, message = "Usa un número entre 0 y 10.") @Max(value = 10, message = "Usa un número entre 0 y 10.") int maxReprogramaciones,
            @Min(value = 1, message = "Usa un número entre 1 y 10.") @Max(value = 10, message = "Usa un número entre 1 y 10.") int bloqueoTrasInasistencias,
            @NotNull(message = "Elige una opción.") Reglas.AccionBloqueo accionBloqueo,
            @NotNull(message = "Elige una opción.") Reglas.FormatoHora formatoHora,
            @Min(value = 0, message = "Usa un número entre 0 y 240.") @Max(value = 240, message = "Usa un número entre 0 y 240.") int trasladoMinimoMin,
            int version) {}

    /** Para todo el equipo: si la clínica puede operar y qué avisos mostrar. */
    @GetMapping("/situacion")
    @PreAuthorize("@permisos.esMiembro()")
    SituacionClinica situacion() {
        var s = clinica.situacion();
        return new SituacionClinica(s.estado(), s.datosCompletos(), s.suscripcion(), s.vence(), s.funciones(), s.modulos());
    }

    @GetMapping
    @PreAuthorize(CONFIGURAR)
    DatosClinica datos() {
        return vista(clinica.datos());
    }

    @PutMapping
    @PreAuthorize(CONFIGURAR)
    DatosClinica cambiarDatos(@Valid @RequestBody EdicionClinica d) {
        return vista(clinica.cambiar(new Datos(d.nombre().strip(), d.tipo(), d.perfil(), d.especialidad(), d.ciudad().strip(),
                Textos.telefono(d.telefono()), d.email().strip(), Textos.opcional(d.nit()), Textos.opcional(d.razonSocial()),
                List.copyOf(d.modulos()), d.version())));
    }

    @PutMapping("/direccion-web")
    @PreAuthorize(CONFIGURAR)
    DatosClinica cambiarDireccionWeb(@Valid @RequestBody Direccion d) {
        return vista(clinica.cambiarDireccionWeb(d.slug()));
    }

    @GetMapping("/logo")
    @PreAuthorize("@permisos.esMiembro()")
    ResponseEntity<byte[]> logo() {
        return Descarga.de(clinica.logo());
    }

    @PutMapping(value = "/logo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize(CONFIGURAR)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void cambiarLogo(@RequestPart MultipartFile archivo) {
        clinica.cambiarLogo(Descarga.bytes(archivo));
    }

    @DeleteMapping("/logo")
    @PreAuthorize(CONFIGURAR)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void quitarLogo() {
        clinica.quitarLogo();
    }

    @GetMapping("/reglas")
    @PreAuthorize(CONFIGURAR)
    Reglas reglas() {
        return clinica.reglas();
    }

    @PutMapping("/reglas")
    @PreAuthorize(CONFIGURAR)
    Reglas cambiarReglas(@Valid @RequestBody EdicionReglas r) {
        if (!List.of(5, 10, 15, 20, 30, 60).contains(r.intervaloSlotsMin())) {
            throw ErrorNegocio.campo("intervaloSlotsMin", "Elige una opción de la lista.");
        }
        return clinica.cambiarReglas(new Reglas(r.reservaOnlineActiva(), r.anticipacionMinimaMin(), r.anticipacionMaximaDias(),
                r.intervaloSlotsMin(), r.requiereAprobacion(), r.respuestaSolicitudHoras(), r.respuestaMinimaAntesHoras(),
                r.cancelacionMinimaHoras(), r.maxReprogramaciones(), r.bloqueoTrasInasistencias(), r.accionBloqueo(),
                r.formatoHora(), r.trasladoMinimoMin(), r.version()));
    }

    private DatosClinica vista(Clinica c) {
        return new DatosClinica(c.nombre(), c.tipo(), c.perfil(), c.especialidad(), c.ciudad(), c.telefono(), c.email(), c.nit(),
                c.razonSocial(), c.modulos(), c.logoId() != null, c.slug(), c.slugEditableDesde(clinica.ahora()), c.version());
    }
}
