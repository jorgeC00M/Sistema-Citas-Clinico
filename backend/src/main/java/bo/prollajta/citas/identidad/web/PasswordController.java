package bo.prollajta.citas.identidad.web;

import bo.prollajta.citas.compartido.web.DatosPeticion;
import bo.prollajta.citas.compartido.web.Limites;
import bo.prollajta.citas.identidad.aplicacion.RestablecerPassword;
import bo.prollajta.citas.identidad.aplicacion.SolicitarRecuperacion;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Duration;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
class PasswordController {

    private static final Duration HORA = Duration.ofHours(1);

    private final SolicitarRecuperacion solicitar;
    private final RestablecerPassword restablecer;
    private final Limites limites;

    PasswordController(SolicitarRecuperacion solicitar, RestablecerPassword restablecer, Limites limites) {
        this.solicitar = solicitar;
        this.restablecer = restablecer;
        this.limites = limites;
    }

    record Solicitud(
            @NotBlank(message = "Escribe tu correo.") @Email(message = "El correo no es válido.")
            @Size(max = 254, message = "El correo es muy largo.") String email) {}

    record PasswordNueva(
            @NotBlank(message = "Falta el código del enlace.") @Size(max = 100, message = "El enlace no es válido.") String token,
            @NotBlank(message = "Escribe una contraseña.") @Size(max = 128, message = "La contraseña es muy larga.") String password) {}

    /** Responde siempre igual, exista o no la cuenta. */
    @PostMapping("/recuperar")
    @ResponseStatus(HttpStatus.ACCEPTED)
    void recuperar(@Valid @RequestBody Solicitud datos) {
        limites.gastar("recuperar-ip", DatosPeticion.actual().ip(), 20, HORA);
        String email = datos.email().strip();
        if (limites.intentar("recuperar-email", email.toLowerCase(Locale.ROOT), 3, HORA)) {
            solicitar.ejecutar(email);
        }
    }

    @PostMapping("/restablecer")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void restablecer(@Valid @RequestBody PasswordNueva datos) {
        limites.gastar("restablecer-ip", DatosPeticion.actual().ip(), 20, HORA);
        restablecer.ejecutar(datos.token(), datos.password());
    }
}
