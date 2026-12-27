package bo.prollajta.citas.identidad.web;

import static bo.prollajta.citas.compartido.Textos.SIN_CONTROL;

import bo.prollajta.citas.compartido.Textos;
import bo.prollajta.citas.compartido.contexto.ContextoOrganizacion;
import bo.prollajta.citas.compartido.web.DatosPeticion;
import bo.prollajta.citas.compartido.web.Limites;
import bo.prollajta.citas.identidad.aplicacion.AceptarInvitacion;
import bo.prollajta.citas.identidad.aplicacion.Registrar;
import bo.prollajta.citas.identidad.aplicacion.VerificarEmail;
import bo.prollajta.citas.plataforma.Organizaciones.Tipo;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Cómo llega una persona nueva: registra su clínica o acepta una invitación. */
@RestController
@RequestMapping("/api/v1/auth")
class RegistroController {

    private static final Duration HORA = Duration.ofHours(1);

    private final Registrar registrar;
    private final VerificarEmail verificar;
    private final AceptarInvitacion aceptar;
    private final Limites limites;
    private final int registrosPorHora;

    RegistroController(Registrar registrar, VerificarEmail verificar, AceptarInvitacion aceptar, Limites limites,
            @Value("${app.acceso.registros-por-hora}") int registrosPorHora) {
        this.registrar = registrar;
        this.verificar = verificar;
        this.aceptar = aceptar;
        this.limites = limites;
        this.registrosPorHora = registrosPorHora;
    }

    record Registro(
            @NotBlank(message = "Escribe tu nombre.") @Size(max = 60, message = "Usa hasta 60 letras.")
            @Pattern(regexp = SIN_CONTROL, message = "El nombre tiene símbolos no permitidos.") String nombre,
            @NotBlank(message = "Escribe tu apellido.") @Size(max = 60, message = "Usa hasta 60 letras.")
            @Pattern(regexp = SIN_CONTROL, message = "El apellido tiene símbolos no permitidos.") String apellido,
            @NotBlank(message = "Escribe tu correo.") @Email(message = "El correo no es válido.")
            @Size(max = 254, message = "El correo es muy largo.") String email,
            @NotBlank(message = "Escribe tu teléfono.") @Size(max = 30, message = "El teléfono es muy largo.") String telefono,
            @NotBlank(message = "Escribe una contraseña.") @Size(max = 128, message = "La contraseña es muy larga.") String password,
            @NotBlank(message = "Escribe el nombre de tu consultorio o clínica.") @Size(max = 80, message = "Usa hasta 80 letras.")
            @Pattern(regexp = SIN_CONTROL, message = "El nombre tiene símbolos no permitidos.") String clinica,
            @NotNull(message = "Elige una opción.") Tipo tipo,
            @NotBlank(message = "Elige una especialidad.") String especialidad,
            @NotBlank(message = "Escribe tu ciudad.") @Size(max = 60, message = "Usa hasta 60 letras.")
            @Pattern(regexp = SIN_CONTROL, message = "La ciudad tiene símbolos no permitidos.") String ciudad) {}

    record Enlace(@NotBlank(message = "Falta el código del enlace.") @Size(max = 100, message = "El enlace no es válido.") String token) {}

    record Aceptacion(
            @NotBlank(message = "Falta el código del enlace.") @Size(max = 100, message = "El enlace no es válido.") String token,
            @Schema(nullable = true) @Size(max = 60, message = "Usa hasta 60 letras.")
            @Pattern(regexp = SIN_CONTROL, message = "El nombre tiene símbolos no permitidos.") String nombre,
            @Schema(nullable = true) @Size(max = 60, message = "Usa hasta 60 letras.")
            @Pattern(regexp = SIN_CONTROL, message = "El apellido tiene símbolos no permitidos.") String apellido,
            @Schema(nullable = true) @Size(max = 128, message = "La contraseña es muy larga.") String password) {}

    @PostMapping("/registro")
    @ResponseStatus(HttpStatus.CREATED)
    void registrar(@Valid @RequestBody Registro d) {
        var datos = new Registrar.Datos(d.nombre().strip(), d.apellido().strip(), d.email().strip(),
                Textos.telefono(d.telefono()), d.password(), d.clinica().strip(), d.tipo(), d.especialidad(), d.ciudad().strip());
        limites.gastar("registro-ip", DatosPeticion.actual().ip(), registrosPorHora, HORA);
        registrar.ejecutar(datos);
    }

    @PostMapping("/verificar")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void verificarEmail(@Valid @RequestBody Enlace d) {
        limites.gastar("enlaces-ip", DatosPeticion.actual().ip(), 30, HORA);
        verificar.ejecutar(d.token());
    }

    @PostMapping("/verificar/reenviar")
    @ResponseStatus(HttpStatus.ACCEPTED)
    void reenviarVerificacion() {
        var usuarioId = ContextoOrganizacion.actual().usuarioId();
        limites.gastar("verificar-usuario", usuarioId.toString(), 3, HORA);
        verificar.reenviar(usuarioId);
    }

    /** Por POST para que el código del enlace no quede en la dirección ni en los logs. */
    @PostMapping("/invitacion")
    AceptarInvitacion.Detalle verInvitacion(@Valid @RequestBody Enlace d) {
        limites.gastar("enlaces-ip", DatosPeticion.actual().ip(), 30, HORA);
        return aceptar.consultar(d.token());
    }

    @PostMapping("/invitacion/aceptar")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void aceptarInvitacion(@Valid @RequestBody Aceptacion d) {
        limites.gastar("enlaces-ip", DatosPeticion.actual().ip(), 30, HORA);
        aceptar.ejecutar(d.token(), new AceptarInvitacion.Datos(Textos.opcional(d.nombre()), Textos.opcional(d.apellido()), d.password()));
    }
}
