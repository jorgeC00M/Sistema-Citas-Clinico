package bo.prollajta.citas.identidad;

import static org.assertj.core.api.Assertions.assertThat;

import bo.prollajta.citas.identidad.aplicacion.EstadoAcceso;
import bo.prollajta.pruebas.Navegador;
import bo.prollajta.pruebas.PruebaIntegracion;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class SesionTest extends PruebaIntegracion {

    private static final String YO = "/api/v1/yo";

    @Autowired private EstadoAcceso estadoAcceso;

    @Test
    void entraConLosDatosDePruebaYLaCookieEstaProtegida() {
        Navegador pedro = navegador();
        var login = pedro.login(" PEDRO@sonrisas.test ", "prueba-local-2027");

        assertThat(login.estado()).isEqualTo(200);
        assertThat(login.cruda().body()).doesNotContain(pedro.cookie());
        assertThat(login.cruda().headers().firstValue("Set-Cookie").orElseThrow())
                .contains("HttpOnly", "SameSite=Strict", "Path=/api/v1/auth", "Max-Age=2592000");
        var yo = pedro.get(YO).cuerpo();
        assertThat(yo.get("clinicaActivaId").asString()).isEqualTo(CLINICA_A.toString());
        assertThat(yo.at("/clinicas/0/roles/0").asString()).isEqualTo("ADMIN");
        assertThat(superusuario().sql("select count(*) from auditoria where accion = 'INICIO_SESION' and usuario_id = ?::uuid and organizacion_id = ?")
                .params(yo.get("id").asString(), CLINICA_A).query(Integer.class).single()).isPositive();
    }

    @Test
    void sinSesionRespondeConElFormatoDeError() {
        var r = navegador().get(YO);
        assertThat(r.estado()).isEqualTo(401);
        assertThat(r.codigo()).isEqualTo("SESION_VENCIDA");
        assertThat(r.cuerpo().at("/error/requestId").asString())
                .isEqualTo(r.cruda().headers().firstValue("X-Request-Id").orElseThrow());
    }

    @Test
    void validaLosDatosPorCampo() {
        var r = navegador().login("", "");
        assertThat(r.estado()).isEqualTo(400);
        assertThat(r.cuerpo().at("/error/detalles/email").asString()).isEqualTo("Escribe tu correo.");
    }

    @Test
    void cincoFallosBloqueanLaCuenta15MinutosYAvisanSinRevelarlo() {
        Persona persona = crearUsuario(CLINICA_A);
        String mensajeCuentaInexistente = navegador().login("nadie@prueba.test", "x").cruda().body().replaceAll("requestId.*", "");
        for (int i = 0; i < 5; i++) {
            assertThat(navegador().login(persona.email(), "incorrecta").estado()).isEqualTo(401);
        }
        var bloqueada = navegador().login(persona.email(), PASSWORD);
        assertThat(bloqueada.estado()).isEqualTo(401);
        assertThat(bloqueada.cruda().body().replaceAll("requestId.*", "")).isEqualTo(mensajeCuentaInexistente);
        assertThat(correos.para(persona.email())).hasSize(1);

        reloj.adelantar(Duration.ofMinutes(16));
        assertThat(navegador().login(persona.email(), PASSWORD).estado()).isEqualTo(200);
    }

    @Test
    void muchosIntentosALaVezNoSaltanElBloqueo() throws Exception {
        Persona persona = crearUsuario(CLINICA_A);
        aLaVez(IntStream.range(0, 20).<Callable<Object>>mapToObj(i -> () -> navegador().login(persona.email(), "mala" + i)).toList());
        assertThat(navegador().login(persona.email(), PASSWORD).estado()).isEqualTo(401);
        assertThat(correos.para(persona.email())).hasSize(1);
    }

    @Test
    void unaMismaIpNoPuedeProbarMuchasCuentas() {
        Navegador atacante = navegador();
        for (int i = 0; i < 30; i++) {
            assertThat(atacante.login("cuenta" + i + "@prueba.test", "x").estado()).isEqualTo(401);
        }
        assertThat(atacante.login("cuenta31@prueba.test", "x").estado()).isEqualTo(429);
    }

    /** CP-PER-05, primera parte. */
    @Test
    void dosPestanasRenuevanALaVezYAmbasSiguenAbiertas() throws Exception {
        Navegador uno = entrar(crearUsuario(CLINICA_A));
        Navegador dos = navegador().conCookie(uno.cookie());

        assertThat(aLaVez(List.<Callable<Navegador.Respuesta>>of(uno::renovar, dos::renovar))).allSatisfy(r -> assertThat(r.estado()).isEqualTo(200));
        assertThat(uno.cookie()).isNotEqualTo(dos.cookie());
        assertThat(uno.renovar().estado()).isEqualTo(200);
        assertThat(dos.renovar().estado()).isEqualTo(200);
        assertThat(uno.get(YO).estado()).isEqualTo(200);
        assertThat(dos.get(YO).estado()).isEqualTo(200);
    }

    /** CP-PER-05, segunda parte. */
    @Test
    void unTokenViejoReutilizadoCierraLaSesionYAvisa() {
        Persona persona = crearUsuario(CLINICA_A);
        Navegador duenio = entrar(persona);
        String robada = duenio.cookie();
        assertThat(duenio.renovar().estado()).isEqualTo(200);
        reloj.adelantar(Duration.ofMinutes(1));

        assertThat(navegador().conCookie(robada).renovar().estado()).isEqualTo(401);
        assertThat(duenio.get(YO).estado()).as("también el access token deja de valer").isEqualTo(401);
        assertThat(duenio.renovar().estado()).isEqualTo(401);
        assertThat(correos.para(persona.email())).hasSize(1);
    }

    @Test
    void laSesionVenceTras12HorasSinUso() {
        Navegador activo = entrar(crearUsuario(CLINICA_A));
        reloj.adelantar(Duration.ofHours(11));
        assertThat(activo.renovar().estado()).isEqualTo(200);
        reloj.adelantar(Duration.ofHours(13));
        assertThat(activo.renovar().estado()).isEqualTo(401);
    }

    @Test
    void salirInvalidaTodoDeInmediato() {
        Navegador persona = entrar(crearUsuario(CLINICA_A));
        String cookie = persona.cookie();
        assertThat(persona.post("/api/v1/auth/salir", Map.of()).estado()).isEqualTo(204);
        assertThat(persona.cookie()).isEmpty();
        assertThat(persona.get(YO).estado()).isEqualTo(401);
        assertThat(navegador().conCookie(cookie).renovar().estado()).isEqualTo(401);
    }

    @Test
    void suspenderOCambiarPermisosRechazaElTokenVigente() {
        Persona persona = crearUsuario(CLINICA_A);
        Navegador navegador = entrar(persona);
        assertThat(navegador.get(YO).estado()).isEqualTo(200);

        superusuario().sql("update membresia set permisos_version = permisos_version + 1 where usuario_id = ?").param(persona.id()).update();
        estadoAcceso.olvidar(persona.id());
        assertThat(navegador.get(YO).estado()).isEqualTo(401);
        navegador.renovar();
        assertThat(navegador.get(YO).estado()).as("al renovar recibe los permisos nuevos").isEqualTo(200);

        superusuario().sql("update membresia set estado = 'SUSPENDIDO' where usuario_id = ?").param(persona.id()).update();
        estadoAcceso.olvidar(persona.id());
        assertThat(navegador.get(YO).estado()).isEqualTo(401);
        navegador.renovar();
        assertThat(navegador.get(YO).cuerpo().get("clinicas").isEmpty()).isTrue();
    }

    /** CP-AIS-06. */
    @Test
    void quienTieneDosClinicasEligeYCambiaSinVolverAEntrar() {
        Navegador luis = entrar(crearUsuario(CLINICA_A, CLINICA_B));
        var yo = luis.get(YO).cuerpo();
        assertThat(yo.get("clinicaActivaId").isNull()).isTrue();
        assertThat(yo.get("clinicas").size()).isEqualTo(2);

        for (var clinica : List.of(CLINICA_A, CLINICA_B)) {
            assertThat(luis.post("/api/v1/auth/organizacion", Map.of("organizacionId", clinica)).estado()).isEqualTo(200);
            assertThat(luis.get(YO).cuerpo().get("clinicaActivaId").asString()).isEqualTo(clinica.toString());
        }
        luis.renovar();
        assertThat(luis.get(YO).cuerpo().get("clinicaActivaId").asString()).isEqualTo(CLINICA_B.toString());
        luis.post("/api/v1/auth/renovar", Map.of("organizacionId", CLINICA_A));
        assertThat(luis.get(YO).cuerpo().get("clinicaActivaId").asString())
                .as("cada pestaña conserva su clínica").isEqualTo(CLINICA_A.toString());
    }

    @Test
    void renovarPidiendoUnaClinicaAjenaNoDaAcceso() {
        Navegador intruso = entrar(crearUsuario(CLINICA_A));
        assertThat(intruso.post("/api/v1/auth/renovar", Map.of("organizacionId", CLINICA_B)).estado()).isEqualTo(200);
        assertThat(intruso.get(YO).cuerpo().get("clinicaActivaId").isNull()).isTrue();
    }

    private static <T> List<T> aLaVez(List<Callable<T>> tareas) throws Exception {
        try (var hilos = Executors.newVirtualThreadPerTaskExecutor()) {
            return hilos.invokeAll(tareas).stream().map(f -> f.resultNow()).toList();
        }
    }
}
