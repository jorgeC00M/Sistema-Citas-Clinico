package bo.prollajta.citas.identidad.web;

import bo.prollajta.citas.compartido.contexto.ContextoOrganizacion;
import bo.prollajta.citas.compartido.error.ErrorNegocio;
import bo.prollajta.citas.compartido.web.DatosPeticion;
import bo.prollajta.citas.compartido.web.Limites;
import bo.prollajta.citas.identidad.aplicacion.AccesoEmitido;
import bo.prollajta.citas.identidad.aplicacion.CambiarOrganizacion;
import bo.prollajta.citas.identidad.aplicacion.CerrarSesion;
import bo.prollajta.citas.identidad.aplicacion.IniciarSesion;
import bo.prollajta.citas.identidad.aplicacion.PropiedadesAcceso;
import bo.prollajta.citas.identidad.aplicacion.RenovarSesion;
import bo.prollajta.citas.identidad.aplicacion.SesionAbierta;
import bo.prollajta.citas.identidad.dominio.Sesion;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Duration;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
class SesionController {

    private static final String COOKIE = "citas_sesion";
    private static final String RUTA_COOKIE = "/api/v1/auth";

    private final IniciarSesion iniciar;
    private final RenovarSesion renovar;
    private final CerrarSesion cerrar;
    private final CambiarOrganizacion cambiar;
    private final Limites limites;
    private final boolean cookieSegura;
    private final int ingresosPorIp;

    SesionController(IniciarSesion iniciar, RenovarSesion renovar, CerrarSesion cerrar, CambiarOrganizacion cambiar,
            Limites limites, PropiedadesAcceso propiedades) {
        this.iniciar = iniciar;
        this.renovar = renovar;
        this.cerrar = cerrar;
        this.cambiar = cambiar;
        this.limites = limites;
        this.cookieSegura = propiedades.cookieSegura();
        this.ingresosPorIp = propiedades.ingresosPorIp();
    }

    record Credenciales(
            @NotBlank(message = "Escribe tu correo.") @Size(max = 254, message = "El correo es muy largo.") String email,
            @NotBlank(message = "Escribe tu contraseña.") @Size(max = 128, message = "La contraseña es muy larga.") String password) {}

    record Renovacion(@Schema(nullable = true) UUID organizacionId) {}

    record Eleccion(@NotNull(message = "Elige una clínica.") UUID organizacionId) {}

    @PostMapping("/login")
    ResponseEntity<AccesoEmitido> login(@Valid @RequestBody Credenciales datos) {
        // La cuenta tiene su propio bloqueo; este límite frena a quien prueba muchas cuentas desde un mismo lugar.
        limites.gastar("login-ip", DatosPeticion.actual().ip(), ingresosPorIp, Duration.ofMinutes(15));
        return conCookie(iniciar.ejecutar(datos.email().strip(), datos.password()));
    }

    @PostMapping("/renovar")
    ResponseEntity<AccesoEmitido> renovar(
            @Parameter(hidden = true) @CookieValue(name = COOKIE, required = false) String token,
            @RequestBody Renovacion datos) {
        if (token == null) {
            throw ErrorNegocio.sesionVencida();
        }
        return conCookie(renovar.ejecutar(token, datos.organizacionId()));
    }

    @PostMapping("/salir")
    ResponseEntity<Void> salir(@Parameter(hidden = true) @CookieValue(name = COOKIE, required = false) String token) {
        if (token != null) {
            cerrar.ejecutar(token);
        }
        return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE, cookie("", Duration.ZERO)).build();
    }

    @PostMapping("/organizacion")
    AccesoEmitido elegir(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody Eleccion datos) {
        return cambiar.ejecutar(ContextoOrganizacion.actual().usuarioId(),
                UUID.fromString(jwt.getClaimAsString("sid")), datos.organizacionId());
    }

    private ResponseEntity<AccesoEmitido> conCookie(SesionAbierta sesion) {
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie(sesion.refreshToken(), Sesion.DURACION))
                .body(sesion.acceso());
    }

    private String cookie(String valor, Duration duracion) {
        return ResponseCookie.from(COOKIE, valor)
                .httpOnly(true).secure(cookieSegura).sameSite("Strict").path(RUTA_COOKIE).maxAge(duracion)
                .build().toString();
    }
}
