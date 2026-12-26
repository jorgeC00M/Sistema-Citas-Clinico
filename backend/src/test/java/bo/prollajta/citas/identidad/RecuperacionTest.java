package bo.prollajta.citas.identidad;

import static org.assertj.core.api.Assertions.assertThat;

import bo.prollajta.pruebas.Navegador;
import bo.prollajta.pruebas.PruebaIntegracion;
import java.time.Duration;
import java.util.Map;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

class RecuperacionTest extends PruebaIntegracion {

    private static final String NUEVA = "otra-clave-bastante-larga";

    @Test
    void cambiaLaPasswordCierraTodoYElEnlaceSirveUnaVez() throws Exception {
        Persona persona = crearUsuario(CLINICA_A);
        Navegador abierto = entrar(persona);
        String token = pedirEnlace(persona);

        assertThat(restablecer(token, NUEVA).estado()).isEqualTo(204);
        assertThat(abierto.get("/api/v1/yo").estado()).isEqualTo(401);
        assertThat(abierto.renovar().estado()).isEqualTo(401);
        assertThat(navegador().login(persona.email(), PASSWORD).estado()).isEqualTo(401);
        assertThat(navegador().login(persona.email(), NUEVA).estado()).isEqualTo(200);
        assertThat(restablecer(token, "una-tercera-clave").codigo()).isEqualTo("ENLACE_VENCIDO");
    }

    @Test
    void elEnlaceVenceA30MinutosYUnoNuevoAnulaElAnterior() throws Exception {
        Persona persona = crearUsuario(CLINICA_A);
        String primero = pedirEnlace(persona);
        Thread.sleep(50);
        navegador().post("/api/v1/auth/recuperar", Map.of("email", persona.email()));
        while (correos.para(persona.email()).size() < 2) {
            Thread.sleep(20);
        }
        String segundo = tokenDe(correos.para(persona.email()).getLast().texto());

        assertThat(restablecer(primero, NUEVA).estado()).isEqualTo(422);
        reloj.adelantar(Duration.ofMinutes(31));
        assertThat(restablecer(segundo, NUEVA).estado()).isEqualTo(422);
    }

    @Test
    void rechazaPasswordsCortasOComunesSinGastarElEnlace() throws Exception {
        String token = pedirEnlace(crearUsuario(CLINICA_A));
        assertThat(restablecer(token, "corta").cuerpo().at("/error/detalles/password").asString()).contains("entre 10");
        assertThat(restablecer(token, "Password123").cuerpo().at("/error/detalles/password").asString()).contains("común");
        assertThat(restablecer(token, NUEVA).estado()).isEqualTo(204);
    }

    @Test
    void noRevelaSiLaCuentaExisteYLimitaLosCorreos() throws Exception {
        Persona persona = crearUsuario(CLINICA_A);
        assertThat(navegador().post("/api/v1/auth/recuperar", Map.of("email", "nadie@prueba.test")).estado()).isEqualTo(202);
        for (int i = 0; i < 5; i++) {
            assertThat(navegador().post("/api/v1/auth/recuperar", Map.of("email", persona.email())).estado()).isEqualTo(202);
        }
        Thread.sleep(500);
        assertThat(correos.para(persona.email())).hasSize(3);
        assertThat(correos.para("nadie@prueba.test")).isEmpty();
    }

    private String pedirEnlace(Persona persona) throws InterruptedException {
        assertThat(navegador().post("/api/v1/auth/recuperar", Map.of("email", persona.email())).estado()).isEqualTo(202);
        return tokenDe(correos.esperarPara(persona.email()).texto());
    }

    private Navegador.Respuesta restablecer(String token, String password) {
        return navegador().post("/api/v1/auth/restablecer", Map.of("token", token, "password", password));
    }

    private static String tokenDe(String texto) {
        var enlace = Pattern.compile("/restablecer#([\\w-]+)").matcher(texto);
        assertThat(enlace.find()).isTrue();
        return enlace.group(1);
    }
}
