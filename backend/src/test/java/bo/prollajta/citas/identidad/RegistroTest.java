package bo.prollajta.citas.identidad;

import static org.assertj.core.api.Assertions.assertThat;

import bo.prollajta.pruebas.Navegador;
import bo.prollajta.pruebas.PruebaIntegracion;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

class RegistroTest extends PruebaIntegracion {

    static Map<String, String> datos(String email) {
        return new HashMap<>(Map.of("nombre", "Eva", "apellido", "Mamani", "email", email, "telefono", "71234567",
                "password", PASSWORD, "clinica", "Dr. José Pérez & Hijos", "tipo", "CONSULTORIO",
                "especialidad", "ODONTOLOGIA_GENERAL", "ciudad", "Cochabamba"));
    }

    @Test
    void creaLaClinicaConSuPruebaYElDuenioYaPuedeEntrar() throws Exception {
        String email = UUID.randomUUID() + "@prueba.test";
        assertThat(navegador().post("/api/v1/auth/registro", datos(email)).estado()).isEqualTo(201);
        Navegador eva = navegador();
        assertThat(eva.login(email, PASSWORD).estado()).isEqualTo(200);

        var yo = eva.get("/api/v1/yo").cuerpo();
        assertThat(yo.at("/clinicas/0/roles").toString()).isEqualTo("[\"ADMIN\",\"PROFESIONAL\"]");
        assertThat(yo.get("emailVerificado").asBoolean()).isFalse();
        assertThat(yo.get("permisos").toString()).contains("equipo.gestionar");
        var clinica = eva.get("/api/v1/organizacion").cuerpo();
        assertThat(clinica.get("slug").asString()).startsWith("dr-jose-perez-hijos");
        assertThat(clinica.get("perfil").asString()).isEqualTo("ODONTOLOGICO");
        assertThat(clinica.get("telefono").asString()).isEqualTo("+59171234567");
        var situacion = eva.get("/api/v1/organizacion/situacion").cuerpo();
        assertThat(situacion.get("suscripcion").asString()).isEqualTo("EN_PRUEBA");
        assertThat(situacion.at("/modulos/0").asString()).isEqualTo("ODONTOGRAMA");

        String enlace = token(correos.esperarPara(email).texto(), "verificar");
        assertThat(navegador().post("/api/v1/auth/verificar", Map.of("token", enlace)).estado()).isEqualTo(204);
        assertThat(eva.get("/api/v1/yo").cuerpo().get("emailVerificado").asBoolean()).isTrue();
        assertThat(navegador().post("/api/v1/auth/verificar", Map.of("token", enlace)).codigo()).isEqualTo("ENLACE_VENCIDO");
    }

    /** D-50. */
    @Test
    void unaClinicaPruebaConVariosProfesionalesYUnConsultorioConUno() {
        for (String tipo : List.of("CLINICA", "CONSULTORIO")) {
            String email = UUID.randomUUID() + "@prueba.test";
            var alta = datos(email);
            alta.put("tipo", tipo);
            navegador().post("/api/v1/auth/registro", alta);
            Navegador duenio = navegador();
            duenio.login(email, PASSWORD);
            assertThat(duenio.get("/api/v1/sedes").cuerpo().at("/0/departamento").asString()).isEqualTo("COCHABAMBA");
            assertThat(duenio.get("/api/v1/profesionales").cuerpo().get("profesionales").size()).isEqualTo(tipo.equals("CLINICA") ? 0 : 1);
            for (int i = 0; i < 2; i++) {
                var invitacion = duenio.post("/api/v1/equipo/invitaciones",
                        Map.of("email", UUID.randomUUID() + "@prueba.test", "roles", List.of("PROFESIONAL"), "nombreProfesional", "Dr. Nuevo"));
                assertThat(invitacion.estado()).as(tipo).isEqualTo(tipo.equals("CLINICA") ? 201 : 422);
            }
        }
    }

    @Test
    void dosClinicasConElMismoNombreTienenDireccionesDistintas() throws Exception {
        String uno = UUID.randomUUID() + "@prueba.test";
        String dos = UUID.randomUUID() + "@prueba.test";
        assertThat(navegador().post("/api/v1/auth/registro", datos(uno)).estado()).isEqualTo(201);
        assertThat(navegador().post("/api/v1/auth/registro", datos(dos)).estado()).isEqualTo(201);
        assertThat(slugDe(uno)).isNotEqualTo(slugDe(dos));
    }

    @Test
    void elCorreoRepetidoNoCreaNada() throws Exception {
        String email = UUID.randomUUID() + "@prueba.test";
        Callable<Integer> alta = () -> navegador().post("/api/v1/auth/registro", datos(email)).estado();
        assertThat(aLaVez(List.of(alta, alta))).containsExactlyInAnyOrder(201, 409);
        assertThat(navegador().post("/api/v1/auth/registro", datos(email.toUpperCase())).codigo()).isEqualTo("EMAIL_REGISTRADO");
        assertThat(superusuario().sql("select count(*) from organizacion where email = ?").param(email).query(Integer.class).single()).isEqualTo(1);
    }

    @Test
    void validaCadaCampo() {
        var malos = datos("no-es-correo");
        malos.put("nombre", "Eva\nBcc: todos@x.com");
        malos.put("clinica", " ");
        var r = navegador().post("/api/v1/auth/registro", malos);
        assertThat(r.estado()).isEqualTo(400);
        assertThat(r.cuerpo().at("/error/detalles").propertyNames()).contains("nombre", "email", "clinica");

        var telefono = datos(UUID.randomUUID() + "@prueba.test");
        telefono.put("telefono", "555");
        assertThat(navegador().post("/api/v1/auth/registro", telefono).cuerpo().at("/error/detalles/telefono").isMissingNode()).isFalse();
        var especialidad = datos(UUID.randomUUID() + "@prueba.test");
        especialidad.put("especialidad", "BRUJERIA");
        assertThat(navegador().post("/api/v1/auth/registro", especialidad).cuerpo().at("/error/detalles/especialidad").isMissingNode()).isFalse();
    }

    @Test
    void elEnlaceDeVerificacionVenceEn24HorasYSePuedePedirOtro() throws Exception {
        String email = UUID.randomUUID() + "@prueba.test";
        navegador().post("/api/v1/auth/registro", datos(email));
        String primero = token(correos.esperarPara(email).texto(), "verificar");
        reloj.adelantar(Duration.ofHours(25));
        assertThat(navegador().post("/api/v1/auth/verificar", Map.of("token", primero)).estado()).isEqualTo(422);
        Navegador eva = navegador();
        eva.login(email, PASSWORD);
        assertThat(eva.post("/api/v1/auth/verificar/reenviar", Map.of()).estado()).isEqualTo(202);
        String segundo = token(correos.para(email).getLast().texto(), "verificar");
        assertThat(navegador().post("/api/v1/auth/verificar", Map.of("token", segundo)).estado()).isEqualTo(204);
    }

    /** El sistema no puede crear un superadministrador ni aunque un error lo intente. */
    @Test
    void laBaseImpideDarseElPermisoDeSuperadmin() {
        assertThat(superusuario().sql("select has_column_privilege('citas_app', 'usuario', 'superadmin', 'update') "
                + "or has_column_privilege('citas_app', 'usuario', 'superadmin', 'insert')").query(Boolean.class).single()).isFalse();
    }

    private static String slugDe(String email) {
        return superusuario().sql("select slug::text from organizacion where email = ?").param(email).query(String.class).single();
    }

    static String token(String texto, String pagina) {
        var enlace = Pattern.compile("/" + pagina + "#([\\w-]+)").matcher(texto);
        assertThat(enlace.find()).isTrue();
        return enlace.group(1);
    }
}
