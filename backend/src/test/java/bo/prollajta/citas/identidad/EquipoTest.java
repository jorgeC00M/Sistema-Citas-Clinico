package bo.prollajta.citas.identidad;

import static bo.prollajta.citas.identidad.RegistroTest.token;
import static org.assertj.core.api.Assertions.assertThat;

import bo.prollajta.pruebas.Navegador;
import bo.prollajta.pruebas.PruebaIntegracion;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.Test;

class EquipoTest extends PruebaIntegracion {

    private static final String INVITACIONES = "/api/v1/equipo/invitaciones";
    private static final String ACEPTAR = "/api/v1/auth/invitacion/aceptar";

    @Test
    void invitaAUnaPersonaNuevaQueCreaSuContrasena() {
        UUID clinica = clinica("CLINICA");
        Navegador admin = entrar(crearMiembro(clinica, "ADMIN"));
        String email = nuevoEmail();
        assertThat(invitar(admin, email, "RECEPCION").estado()).isEqualTo(201);
        assertThat(invitar(admin, email, "RECEPCION").estado()).isEqualTo(400);

        String enlace = enlaceDe(email);
        var detalle = navegador().post("/api/v1/auth/invitacion", Map.of("token", enlace)).cuerpo();
        assertThat(detalle.get("email").asString()).isEqualTo(email);
        assertThat(detalle.get("tieneCuenta").asBoolean()).isFalse();
        assertThat(navegador().post(ACEPTAR, Map.of("token", enlace)).estado()).isEqualTo(400);
        assertThat(aceptar(enlace).estado()).isEqualTo(204);
        assertThat(aceptar(enlace).codigo()).isEqualTo("ENLACE_VENCIDO");

        Navegador nueva = navegador();
        nueva.login(email, PASSWORD);
        var yo = nueva.get("/api/v1/yo").cuerpo();
        assertThat(yo.get("clinicaActivaId").asString()).isEqualTo(clinica.toString());
        assertThat(yo.get("emailVerificado").asBoolean()).isTrue();
        assertThat(yo.get("permisos").toString()).contains("agenda.ver").doesNotContain("equipo.gestionar");
    }

    @Test
    void quienYaTieneCuentaSoloSumaUnaClinica() {
        Persona luis = crearUsuario(CLINICA_A);
        verificar(luis);
        invitar(entrar(crearMiembro(clinica("CLINICA"), "ADMIN")), luis.email(), "PROFESIONAL");
        String enlace = enlaceDe(luis.email());
        assertThat(navegador().post("/api/v1/auth/invitacion", Map.of("token", enlace)).cuerpo().get("tieneCuenta").asBoolean()).isTrue();
        assertThat(navegador().post(ACEPTAR, Map.of("token", enlace)).estado()).isEqualTo(204);
        assertThat(entrar(luis).get("/api/v1/yo").cuerpo().get("clinicas").size()).isEqualTo(2);
    }

    /** Alguien registró el correo de otra persona, sin confirmarlo, para esperar a que la inviten. */
    @Test
    void unaCuentaSinConfirmarNoHeredaLaInvitacion() {
        String email = nuevoEmail();
        var registro = RegistroTest.datos(email);
        registro.put("password", "clave-del-impostor");
        navegador().post("/api/v1/auth/registro", registro);
        Navegador impostor = navegador();
        impostor.login(email, "clave-del-impostor");
        correos.para(email);

        UUID clinica = clinica("CLINICA");
        invitar(entrar(crearMiembro(clinica, "ADMIN")), email, "RECEPCION");
        assertThat(aceptar(enlaceDe(email)).estado()).isEqualTo(204);

        assertThat(impostor.get("/api/v1/yo").estado()).isEqualTo(401);
        assertThat(impostor.renovar().estado()).isEqualTo(401);
        assertThat(navegador().login(email, "clave-del-impostor").estado()).isEqualTo(401);
        assertThat(navegador().login(email, PASSWORD).estado()).isEqualTo(200);
    }

    @Test
    void laInvitacionVenceEn7DiasSeReenviaYSeAnula() {
        Persona persona = crearMiembro(clinica("CLINICA"), "ADMIN");
        String email = nuevoEmail();
        invitar(entrar(persona), email, "RECEPCION");
        String vencido = enlaceDe(email);
        reloj.adelantar(Duration.ofDays(8));
        assertThat(aceptar(vencido).estado()).isEqualTo(422);

        Navegador admin = entrar(persona);
        String id = admin.get("/api/v1/equipo").cuerpo().at("/invitaciones/0/id").asString();
        assertThat(admin.post(INVITACIONES + "/" + id + "/reenviar", Map.of()).estado()).isEqualTo(204);
        String nuevo = enlaceDe(email);
        assertThat(aceptar(vencido).estado()).isEqualTo(422);
        assertThat(admin.delete(INVITACIONES + "/" + id).estado()).isEqualTo(204);
        assertThat(aceptar(nuevo).estado()).isEqualTo(422);
    }

    @Test
    void elLimiteDeProfesionalesCuentaInvitacionesYResisteDosALaVez() throws Exception {
        UUID clinica = clinica("PROFESIONAL");
        Navegador admin = entrar(crearMiembro(clinica, "ADMIN"));
        var juntas = aLaVez(List.<Callable<Navegador.Respuesta>>of(
                () -> invitar(admin, nuevoEmail(), "PROFESIONAL"), () -> invitar(admin, nuevoEmail(), "PROFESIONAL")));
        assertThat(juntas).extracting(Navegador.Respuesta::estado).containsExactlyInAnyOrder(201, 422);
        assertThat(invitar(admin, nuevoEmail(), "RECEPCION").estado()).as("recepción no tiene límite").isEqualTo(201);

        String propia = admin.get("/api/v1/equipo").cuerpo().at("/miembros/0/id").asString();
        var r = admin.put("/api/v1/equipo/miembros/" + propia + "/roles", Map.of("roles", List.of("ADMIN", "PROFESIONAL")));
        assertThat(r.codigo()).isEqualTo("LIMITE_DEL_PLAN");
    }

    /** Se quita el acceso, no la agenda: vuelve a su mismo perfil. */
    @Test
    void unMiembroQuePasaAAtenderRecibeUnSoloPerfil() {
        UUID clinica = clinica("CLINICA");
        Persona persona = crearMiembro(clinica, "ADMIN");
        Navegador admin = entrar(persona);
        for (var roles : List.of(List.of("ADMIN", "PROFESIONAL"), List.of("ADMIN"), List.of("ADMIN", "PROFESIONAL"))) {
            assertThat(admin.put("/api/v1/equipo/miembros/" + miembroId(persona) + "/roles", Map.of("roles", roles)).estado()).isEqualTo(204);
            admin.renovar();
        }
        var lista = admin.get("/api/v1/profesionales").cuerpo().get("profesionales");
        assertThat(lista.size()).isEqualTo(1);
        assertThat(lista.at("/0/soyYo").asBoolean()).isTrue();
        assertThat(admin.post(INVITACIONES, Map.of("email", nuevoEmail(), "roles", List.of("PROFESIONAL"))).cuerpo()
                .at("/error/detalles/nombreProfesional").asString()).isNotEmpty();
    }

    /** CP-PER-04. */
    @Test
    void suspenderCortaElAccesoEnLaSiguienteAccion() {
        UUID clinica = clinica("CLINICA");
        Navegador admin = entrar(crearMiembro(clinica, "ADMIN"));
        Persona carla = crearMiembro(clinica, "RECEPCION");
        Navegador abierta = entrar(carla);
        assertThat(abierta.get("/api/v1/organizacion/situacion").estado()).isEqualTo(200);
        assertThat(admin.post("/api/v1/equipo/miembros/" + miembroId(carla) + "/suspender", Map.of()).estado()).isEqualTo(204);
        assertThat(abierta.get("/api/v1/organizacion/situacion").estado()).isEqualTo(401);
        abierta.renovar();
        assertThat(abierta.get("/api/v1/organizacion/situacion").estado()).isEqualTo(403);

        assertThat(admin.post("/api/v1/equipo/miembros/" + miembroId(carla) + "/reactivar", Map.of()).estado()).isEqualTo(204);
        assertThat(entrar(carla).get("/api/v1/organizacion/situacion").estado()).isEqualTo(200);
    }

    @Test
    void cambiarRolesQuitaElPermisoDeInmediato() {
        UUID clinica = clinica("CLINICA");
        Navegador admin = entrar(crearMiembro(clinica, "ADMIN"));
        Persona otra = crearMiembro(clinica, "ADMIN");
        Navegador abierta = entrar(otra);
        assertThat(abierta.get("/api/v1/equipo").estado()).isEqualTo(200);
        admin.put("/api/v1/equipo/miembros/" + miembroId(otra) + "/roles", Map.of("roles", List.of("RECEPCION")));
        assertThat(abierta.get("/api/v1/equipo").estado()).isEqualTo(401);
        abierta.renovar();
        assertThat(abierta.get("/api/v1/equipo").estado()).isEqualTo(403);
    }

    @Test
    void siempreQuedaUnAdministradorAunqueDosSeQuitenALaVez() throws Exception {
        UUID clinica = clinica("CLINICA");
        Persona una = crearMiembro(clinica, "ADMIN");
        Persona dos = crearMiembro(clinica, "ADMIN");
        Navegador a = entrar(una);
        Navegador b = entrar(dos);
        assertThat(a.post("/api/v1/equipo/miembros/" + miembroId(una) + "/suspender", Map.of()).codigo()).isEqualTo("ERES_TU");
        aLaVez(List.<Callable<Navegador.Respuesta>>of(
                () -> a.put("/api/v1/equipo/miembros/" + miembroId(una) + "/roles", Map.of("roles", List.of("RECEPCION"))),
                () -> b.put("/api/v1/equipo/miembros/" + miembroId(dos) + "/roles", Map.of("roles", List.of("RECEPCION")))));
        assertThat(superusuario().sql("select count(*) from membresia where organizacion_id = ? and 'ADMIN' = any(roles)")
                .param(clinica).query(Integer.class).single()).isEqualTo(1);
    }

    private UUID clinica(String plan) {
        return crearClinica(plan, "VIGENTE", Duration.ofDays(60));
    }

    private static String nuevoEmail() {
        return UUID.randomUUID() + "@prueba.test";
    }

    private static Navegador.Respuesta invitar(Navegador admin, String email, String rol) {
        return admin.post(INVITACIONES, rol.equals("PROFESIONAL")
                ? Map.of("email", email, "roles", List.of(rol), "nombreProfesional", "Dr. Nuevo") : Map.of("email", email, "roles", List.of(rol)));
    }

    private Navegador.Respuesta aceptar(String token) {
        return navegador().post(ACEPTAR, Map.of("token", token, "nombre", "Carla", "apellido", "Quispe", "password", PASSWORD));
    }

    private String enlaceDe(String email) {
        return token(correos.para(email).getLast().texto(), "invitacion");
    }

    private static UUID miembroId(Persona persona) {
        return superusuario().sql("select id from membresia where usuario_id = ?").param(persona.id()).query(UUID.class).single();
    }

    private static void verificar(Persona persona) {
        superusuario().sql("update usuario set email_verificado_en = now() where id = ?").param(persona.id()).update();
    }
}
