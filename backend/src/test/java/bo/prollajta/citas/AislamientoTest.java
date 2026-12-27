package bo.prollajta.citas;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import bo.prollajta.citas.auditoria.Auditoria;
import bo.prollajta.citas.compartido.contexto.Contexto;
import bo.prollajta.citas.compartido.contexto.Transacciones;
import bo.prollajta.citas.profesionales.ProfesionalesTest;
import bo.prollajta.pruebas.Navegador;
import bo.prollajta.pruebas.PruebaIntegracion;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

/** Una clínica no puede ver datos de otra: es la condición de cierre de M0. */
@Import(AislamientoTest.ConsultaDescuidada.class)
class AislamientoTest extends PruebaIntegracion {

    /**
     * Cómo se prueba el aislamiento de cada endpoint (CP-AIS-02). Un endpoint nuevo hace fallar la prueba hasta que se
     * agregue aquí, junto con su prueba de acceso a datos de otra clínica.
     */
    private static final Map<String, String> ENDPOINTS = Map.ofEntries(
            Map.entry("/api/v1/auth/login", "sin datos de clínicas"),
            Map.entry("/api/v1/auth/renovar", "SesionTest.renovarPidiendoUnaClinicaAjenaNoDaAcceso"),
            Map.entry("/api/v1/auth/salir", "sin datos de clínicas"),
            Map.entry("/api/v1/auth/recuperar", "sin datos de clínicas"),
            Map.entry("/api/v1/auth/restablecer", "sin datos de clínicas"),
            Map.entry("/api/v1/auth/organizacion", "AislamientoTest.elegirUnaClinicaAjenaResponde404"),
            Map.entry("/api/v1/yo", "AislamientoTest.yoSoloMuestraLasPropias"),
            Map.entry("/api/v1/auth/registro", "sin datos de clínicas"),
            Map.entry("/api/v1/auth/verificar", "sin datos de clínicas"),
            Map.entry("/api/v1/auth/verificar/reenviar", "sin datos de clínicas"),
            Map.entry("/api/v1/auth/invitacion", "el enlace es el permiso: EquipoTest"),
            Map.entry("/api/v1/auth/invitacion/aceptar", "el enlace es el permiso: EquipoTest"),
            Map.entry("/api/v1/catalogos/especialidades", "catálogo público"),
            Map.entry("/api/v1/organizacion", "sin identificadores: usa la clínica de la sesión"),
            Map.entry("/api/v1/organizacion/situacion", "sin identificadores: usa la clínica de la sesión"),
            Map.entry("/api/v1/organizacion/direccion-web", "sin identificadores: usa la clínica de la sesión"),
            Map.entry("/api/v1/organizacion/logo", "sin identificadores: usa la clínica de la sesión"),
            Map.entry("/api/v1/organizacion/reglas", "sin identificadores: usa la clínica de la sesión"),
            Map.entry("/api/v1/suscripcion", "sin identificadores: usa la clínica de la sesión"),
            Map.entry("/api/v1/suscripcion/pagos", "sin identificadores: usa la clínica de la sesión"),
            Map.entry("/api/v1/auditoria", "AislamientoTest.cadaClinicaVeSoloSuEquipoYSuAuditoria"),
            Map.entry("/api/v1/equipo", "AislamientoTest.cadaClinicaVeSoloSuEquipoYSuAuditoria"),
            Map.entry("/api/v1/equipo/invitaciones", "sin identificadores: usa la clínica de la sesión"),
            Map.entry("/api/v1/equipo/invitaciones/{id}/reenviar", "AislamientoTest.nadieGestionaElEquipoDeOtraClinica"),
            Map.entry("/api/v1/equipo/invitaciones/{id}", "AislamientoTest.nadieGestionaElEquipoDeOtraClinica"),
            Map.entry("/api/v1/equipo/miembros/{id}/roles", "AislamientoTest.nadieGestionaElEquipoDeOtraClinica"),
            Map.entry("/api/v1/equipo/miembros/{id}/suspender", "AislamientoTest.nadieGestionaElEquipoDeOtraClinica"),
            Map.entry("/api/v1/equipo/miembros/{id}/reactivar", "AislamientoTest.nadieGestionaElEquipoDeOtraClinica"),
            Map.entry("/api/v1/sedes", "AislamientoTest.cadaClinicaTieneSuPropiaAgenda"),
            Map.entry("/api/v1/profesionales", "AislamientoTest.cadaClinicaTieneSuPropiaAgenda"),
            Map.entry("/api/v1/servicios", "AislamientoTest.cadaClinicaTieneSuPropiaAgenda"),
            Map.entry("/api/v1/servicios/plantillas", "catálogo común"),
            Map.entry("/api/v1/servicios/desde-plantillas", "AislamientoTest.cadaClinicaTieneSuPropiaAgenda"),
            Map.entry("/api/v1/cierres", "AislamientoTest.cadaClinicaTieneSuPropiaAgenda"),
            Map.entry("/api/v1/inicio", "AislamientoTest.cadaClinicaTieneSuPropiaAgenda"),
            Map.entry("/api/v1/profesionales/preferentes", "AislamientoTest.cadaClinicaTieneSuPropiaAgenda"),
            Map.entry("/api/v1/feriados", "AislamientoTest.cadaClinicaTieneSuPropiaAgenda"),
            Map.entry("/api/v1/feriados/{id}", "AislamientoTest.cadaClinicaTieneSuPropiaAgenda"),
            Map.entry("/api/v1/sedes/{id}", "AislamientoTest.nadieTocaLaAgendaDeOtraClinica"),
            Map.entry("/api/v1/sedes/{id}/activar", "AislamientoTest.nadieTocaLaAgendaDeOtraClinica"),
            Map.entry("/api/v1/sedes/{id}/desactivar", "AislamientoTest.nadieTocaLaAgendaDeOtraClinica"),
            Map.entry("/api/v1/profesionales/{id}", "AislamientoTest.nadieTocaLaAgendaDeOtraClinica"),
            Map.entry("/api/v1/profesionales/{id}/activar", "AislamientoTest.nadieTocaLaAgendaDeOtraClinica"),
            Map.entry("/api/v1/profesionales/{id}/desactivar", "AislamientoTest.nadieTocaLaAgendaDeOtraClinica"),
            Map.entry("/api/v1/profesionales/{id}/foto", "AislamientoTest.nadieTocaLaAgendaDeOtraClinica"),
            Map.entry("/api/v1/profesionales/{id}/servicios", "AislamientoTest.nadieTocaLaAgendaDeOtraClinica"),
            Map.entry("/api/v1/profesionales/{id}/horario-semanal", "AislamientoTest.nadieTocaLaAgendaDeOtraClinica"),
            Map.entry("/api/v1/profesionales/{id}/horario-semanal/{desde}", "AislamientoTest.nadieTocaLaAgendaDeOtraClinica"),
            Map.entry("/api/v1/profesionales/{id}/excepciones", "AislamientoTest.nadieTocaLaAgendaDeOtraClinica"),
            Map.entry("/api/v1/profesionales/{id}/excepciones/{excepcionId}", "AislamientoTest.nadieTocaLaAgendaDeOtraClinica"),
            Map.entry("/api/v1/profesionales/{id}/disponibilidad-efectiva", "AislamientoTest.nadieTocaLaAgendaDeOtraClinica"),
            Map.entry("/api/v1/servicios/{id}", "AislamientoTest.nadieTocaLaAgendaDeOtraClinica"),
            Map.entry("/api/v1/servicios/{id}/activar", "AislamientoTest.nadieTocaLaAgendaDeOtraClinica"),
            Map.entry("/api/v1/servicios/{id}/desactivar", "AislamientoTest.nadieTocaLaAgendaDeOtraClinica"),
            Map.entry("/api/v1/cierres/{id}", "AislamientoTest.nadieTocaLaAgendaDeOtraClinica"),
            Map.entry("/api/v1/plataforma/organizaciones", "solo superadministrador: PermisosTest"),
            Map.entry("/api/v1/plataforma/organizaciones/{id}", "solo superadministrador: PermisosTest"),
            Map.entry("/api/v1/plataforma/organizaciones/{id}/pagos/{pagoId}/comprobante", "solo superadministrador: PermisosTest"),
            Map.entry("/api/v1/plataforma/organizaciones/{id}/pagos/{pagoId}/confirmar", "solo superadministrador: PermisosTest"),
            Map.entry("/api/v1/plataforma/organizaciones/{id}/pagos/{pagoId}/rechazar", "solo superadministrador: PermisosTest"),
            Map.entry("/api/v1/plataforma/organizaciones/{id}/extender-prueba", "solo superadministrador: PermisosTest"),
            Map.entry("/api/v1/plataforma/organizaciones/{id}/cambiar-plan", "solo superadministrador: PermisosTest"),
            Map.entry("/api/v1/plataforma/organizaciones/{id}/suspender", "solo superadministrador: PermisosTest"),
            Map.entry("/api/v1/plataforma/organizaciones/{id}/reactivar", "solo superadministrador: PermisosTest"));

    @Autowired private JdbcClient db;
    @Autowired private Transacciones transacciones;
    @Autowired private Auditoria auditoria;
    @Autowired @Qualifier("requestMappingHandlerMapping") private RequestMappingHandlerMapping rutas;

    @Test
    void todoEndpointTieneSuPruebaDeAislamiento() {
        var existentes = new TreeSet<String>();
        rutas.getHandlerMethods().forEach((ruta, metodo) -> {
            if (metodo.getBeanType().getPackageName().startsWith("bo.prollajta")
                    && metodo.getBeanType() != ConsultaDescuidada.class) {
                existentes.addAll(ruta.getPatternValues());
            }
        });
        assertThat(existentes).containsExactlyInAnyOrderElementsOf(ENDPOINTS.keySet());
    }

    @Test
    void elegirUnaClinicaAjenaResponde404() {
        Navegador intruso = entrar(crearUsuario(CLINICA_A));
        var ajena = intruso.post("/api/v1/auth/organizacion", Map.of("organizacionId", CLINICA_B));
        var inexistente = intruso.post("/api/v1/auth/organizacion", Map.of("organizacionId", UUID.randomUUID()));
        assertThat(ajena.estado()).isEqualTo(404);
        assertThat(ajena.codigo()).isEqualTo(inexistente.codigo());
        assertThat(intruso.get("/api/v1/yo").cuerpo().get("clinicaActivaId").asString()).isEqualTo(CLINICA_A.toString());
    }

    @Test
    void yoSoloMuestraLasPropias() {
        assertThat(entrar(crearUsuario(CLINICA_A)).get("/api/v1/yo").cruda().body()).doesNotContain(CLINICA_B.toString());
    }

    @Test
    void cadaClinicaVeSoloSuEquipoYSuAuditoria() {
        Persona ajena = crearMiembro(CLINICA_B, "ADMIN");
        UUID enB = registrar(CLINICA_B);
        Navegador admin = entrar(crearMiembro(CLINICA_A, "ADMIN"));

        assertThat(admin.get("/api/v1/equipo").cruda().body()).contains("carla@sonrisas.test").doesNotContain(ajena.email(), "mario@drlopez.test");
        var ids = superusuario().sql("select id from auditoria where organizacion_id = ?").param(CLINICA_B).query(UUID.class).list();
        assertThat(ids).isNotEmpty();
        assertThat(admin.get("/api/v1/auditoria").cruda().body()).doesNotContain(ids.stream().map(UUID::toString).toArray(String[]::new));
        assertThat(enB).isNotNull();
    }

    @Test
    void nadieGestionaElEquipoDeOtraClinica() {
        Persona victima = crearMiembro(CLINICA_B, "RECEPCION");
        Navegador adminB = entrar(crearMiembro(CLINICA_B, "ADMIN"));
        String email = UUID.randomUUID() + "@prueba.test";
        assertThat(adminB.post("/api/v1/equipo/invitaciones", Map.of("email", email, "roles", List.of("RECEPCION"))).estado()).isEqualTo(201);
        UUID invitacion = superusuario().sql("select id from invitacion where email = ?::citext").param(email).query(UUID.class).single();
        UUID miembro = superusuario().sql("select id from membresia where usuario_id = ?").param(victima.id()).query(UUID.class).single();

        Navegador intruso = entrar(crearMiembro(CLINICA_A, "ADMIN"));
        assertThat(List.of(
                intruso.post("/api/v1/equipo/invitaciones/" + invitacion + "/reenviar", Map.of()),
                intruso.delete("/api/v1/equipo/invitaciones/" + invitacion),
                intruso.put("/api/v1/equipo/miembros/" + miembro + "/roles", Map.of("roles", List.of("ADMIN"))),
                intruso.post("/api/v1/equipo/miembros/" + miembro + "/suspender", Map.of()),
                intruso.post("/api/v1/equipo/miembros/" + miembro + "/reactivar", Map.of())))
                .allSatisfy(r -> assertThat(r.estado()).isEqualTo(404));
        assertThat(entrar(victima).get("/api/v1/yo").estado()).isEqualTo(200);
    }

    @Test
    void cadaClinicaTieneSuPropiaAgenda() {
        Navegador admin = entrar(crearMiembro(CLINICA_A, "ADMIN"));
        assertThat(admin.get("/api/v1/profesionales").cruda().body()).contains("Ana Rojas").doesNotContain("Mario López");
        assertThat(admin.get("/api/v1/servicios").cruda().body()).contains("Endodoncia").doesNotContain("Consulta general");
        assertThat(admin.get("/api/v1/sedes").cruda().body()).contains("Ballivián").doesNotContain("Calle España");

        // Usar algo de otra clínica dentro de lo propio.
        String deB = ajeno("profesional");
        assertThat(List.of(
                admin.put("/api/v1/profesionales/preferentes", Map.of("profesionales", List.of(deB))),
                admin.post("/api/v1/servicios", Map.of("servicio", ProfesionalesTest.servicio("Intruso"), "profesionales", List.of(deB))),
                admin.post("/api/v1/servicios/desde-plantillas", Map.of("plantillas", List.of(311), "profesionales", List.of(deB)))))
                .allSatisfy(r -> assertThat(r.estado()).isEqualTo(404));
        assertThat(admin.post("/api/v1/cierres", Map.of("inicio", "2099-01-01T00:00", "fin", "2099-01-02T00:00", "sedeId", ajeno("sede"))).estado()).isEqualTo(400);

        // Los feriados son comunes; decidir si se atiende es de cada clínica.
        int navidad = superusuario().sql("select id from feriado where fecha = '2028-12-25'").query(Integer.class).single();
        assertThat(admin.put("/api/v1/feriados/" + navidad, Map.of("atiende", true)).estado()).isEqualTo(204);
        var enB = entrar(crearMiembro(CLINICA_B, "ADMIN")).get("/api/v1/feriados?anio=2028").cuerpo();
        assertThat(enB.get(enB.size() - 1).get("atiende").asBoolean()).isFalse();
    }

    @Test
    void nadieTocaLaAgendaDeOtraClinica() {
        Navegador intruso = entrar(crearMiembro(CLINICA_A, "ADMIN,PROFESIONAL"));
        Navegador adminB = entrar(crearMiembro(CLINICA_B, "ADMIN"));
        String p = "/api/v1/profesionales/" + ajeno("profesional");
        String sede = "/api/v1/sedes/" + ajeno("sede");
        String servicio = "/api/v1/servicios/" + ajeno("servicio");
        var futuro = Map.of("tipo", "BLOQUEO", "inicio", "2099-01-01T00:00", "fin", "2099-01-02T00:00");
        assertThat(adminB.post("/api/v1/cierres", futuro).estado()).isEqualTo(201);
        assertThat(adminB.post(p + "/excepciones", futuro).estado()).isEqualTo(201);
        String cierre = ajeno("excepcion_horario where profesional_id is null and");
        String excepcion = ajeno("excepcion_horario where profesional_id is not null and");

        assertThat(List.of(
                intruso.get(p), intruso.put(p, ProfesionalesTest.perfil("X")), intruso.post(p + "/activar", Map.of()), intruso.post(p + "/desactivar", Map.of()),
                intruso.get(p + "/foto"), intruso.delete(p + "/foto"), intruso.subir("PUT", p + "/foto", null, new byte[] {1}),
                intruso.get(p + "/servicios"), intruso.put(p + "/servicios", Map.of("servicios", List.of())),
                intruso.get(p + "/horario-semanal"), intruso.put(p + "/horario-semanal", Map.of("bloques", List.of(), "version", 1)),
                intruso.delete(p + "/horario-semanal/2099-01-01"), intruso.get(p + "/excepciones"), intruso.post(p + "/excepciones", futuro),
                intruso.delete(p + "/excepciones/" + excepcion), intruso.get(p + "/disponibilidad-efectiva?desde=2027-01-04"),
                intruso.put(sede, ProfesionalesTest.sede("X")), intruso.post(sede + "/activar", Map.of()), intruso.post(sede + "/desactivar", Map.of()),
                intruso.put(servicio, ProfesionalesTest.servicio("X")), intruso.post(servicio + "/activar", Map.of()),
                intruso.post(servicio + "/desactivar", Map.of()), intruso.delete("/api/v1/cierres/" + cierre)))
                .allSatisfy(r -> assertThat(r.estado()).isEqualTo(404));
        assertThat(adminB.delete("/api/v1/cierres/" + cierre).estado()).isEqualTo(204);
        assertThat(adminB.delete(p + "/excepciones/" + excepcion).estado()).isEqualTo(204);
    }

    /** Algo que existe, pero en la clínica B. */
    private static String ajeno(String tabla) {
        return superusuario().sql("select id from " + (tabla.contains("where") ? tabla : tabla + " where") + " organizacion_id = ? order by creado_en limit 1")
                .param(CLINICA_B).query(UUID.class).single().toString();
    }

    @Test
    void leerPorIdUnRegistroDeOtraClinicaResponde404() {
        UUID deB = registrar(CLINICA_B);
        Navegador deLaA = entrar(crearUsuario(CLINICA_A));
        Navegador deLaB = entrar(crearUsuario(CLINICA_B));
        assertThat(deLaA.get("/api/v1/descuidada/" + deB).estado()).isEqualTo(404);
        assertThat(deLaB.get("/api/v1/descuidada/" + deB).estado()).isEqualTo(200);
    }

    /** CP-AIS-03. */
    @Test
    void sinClinicaDefinidaLaBaseNoDevuelveFilas() {
        registrar(CLINICA_A);
        assertThat(contar("auditoria")).isZero();
        assertThat(contar("membresia")).isZero();
        assertThat(transacciones.<Integer>en(Contexto.soloUsuario(null), () -> contar("auditoria"))).isZero();
        assertThat(transacciones.<Integer>en(Contexto.de(CLINICA_A, null), () -> contar("auditoria"))).isPositive();
    }

    @Test
    void noSePuedeEscribirANombreDeOtraClinica() {
        assertThatThrownBy(() -> transacciones.hacerEn(Contexto.de(CLINICA_A, null), () ->
                db.sql("insert into auditoria (organizacion_id, accion, entidad) values (?, 'X', 'x')").param(CLINICA_B).update()))
                .hasMessageContaining("row-level security");
    }

    @Test
    void laAuditoriaNoSePuedeCambiarNiBorrar() {
        for (String sql : List.of("update auditoria set accion = 'X'", "delete from auditoria", "truncate auditoria")) {
            assertThatThrownBy(() -> transacciones.hacerEn(Contexto.de(CLINICA_A, null), () -> db.sql(sql).update()))
                    .hasMessageContaining("permission denied");
        }
    }

    /** CP-AIS-04: 200 peticiones de A y B, con una consulta que olvidó filtrar por clínica. */
    @Test
    void doscientasPeticionesMezcladasNuncaCruzanDatos() throws Exception {
        registrar(CLINICA_A);
        registrar(CLINICA_B);
        Navegador a = entrar(crearUsuario(CLINICA_A));
        Navegador b = entrar(crearUsuario(CLINICA_B));
        try (var hilos = Executors.newVirtualThreadPerTaskExecutor()) {
            var respuestas = hilos.invokeAll(IntStream.range(0, 200)
                    .<Callable<String>>mapToObj(i -> () -> (i % 2 == 0 ? a : b).get("/api/v1/descuidada").cruda().body()).toList());
            for (int i = 0; i < 200; i++) {
                assertThat(respuestas.get(i).get()).isEqualTo("[\"" + (i % 2 == 0 ? CLINICA_A : CLINICA_B) + "\"]");
            }
        }
    }

    /** Falla si una migración futura crea una tabla de negocio y olvida protegerla. */
    @Test
    void todaTablaConClinicaTieneRlsForzado() {
        var desprotegidas = superusuario().sql("""
                select c.relname from pg_class c
                join pg_attribute a on a.attrelid = c.oid and a.attname = 'organizacion_id' and not a.attisdropped
                where c.relkind in ('r', 'p') and c.relnamespace = 'public'::regnamespace
                  and not (c.relrowsecurity and c.relforcerowsecurity
                           and exists (select 1 from pg_policy p where p.polrelid = c.oid))
                """).query(String.class).list();
        assertThat(desprotegidas).isEmpty();
    }

    /** Una tabla sin organizacion_id tiene que estar justificada en 01_TRANSVERSAL §1. */
    @Test
    void lasTablasSinClinicaSonSoloLasPrevistas() {
        assertThat(superusuario().sql("""
                select c.relname from pg_class c
                where c.relkind in ('r', 'p') and c.relnamespace = 'public'::regnamespace
                  and not exists (select 1 from pg_attribute a where a.attrelid = c.oid and a.attname = 'organizacion_id')
                """).query(String.class).list())
                .containsExactlyInAnyOrder("organizacion", "usuario", "sesion", "sesion_token", "recuperacion_password",
                        "verificacion_email", "especialidad", "plantilla_servicio", "feriado", "plan", "plan_funcion", "scheduled_tasks", "flyway_schema_history");
    }

    @Test
    void elUsuarioDeLaAplicacionNoTienePrivilegios() {
        assertThat(db.sql("select rolsuper or rolbypassrls or rolcreaterole from pg_roles where rolname = current_user")
                .query(Boolean.class).single()).isFalse();
        assertThat(db.sql("select count(*) from pg_tables where schemaname = 'public' and tableowner = current_user")
                .query(Integer.class).single()).isZero();
    }

    private UUID registrar(UUID clinica) {
        UUID id = UUID.randomUUID();
        transacciones.hacerEn(Contexto.de(clinica, null), () -> auditoria.registrar("PRUEBA", "prueba", id));
        return id;
    }

    private Integer contar(String tabla) {
        return db.sql("select count(*) from " + tabla).query(Integer.class).single();
    }

    /** Lo que pasaría si alguien olvida filtrar por clínica: la base debe protegerlo igual. */
    @RestController
    @Transactional
    static class ConsultaDescuidada {

        @Autowired private JdbcClient db;

        @GetMapping("/api/v1/descuidada")
        public List<UUID> todas() {
            return db.sql("select distinct organizacion_id from auditoria").query(UUID.class).list();
        }

        @GetMapping("/api/v1/descuidada/{id}")
        public String una(@PathVariable UUID id) {
            return db.sql("select accion from auditoria where entidad_id = ?").param(id).query(String.class).optional()
                    .map(accion -> "\"" + accion + "\"")
                    .orElseThrow(bo.prollajta.citas.compartido.error.ErrorNegocio::noEncontrado);
        }
    }
}
