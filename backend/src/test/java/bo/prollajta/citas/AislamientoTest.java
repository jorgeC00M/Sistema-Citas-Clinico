package bo.prollajta.citas;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import bo.prollajta.citas.auditoria.Auditoria;
import bo.prollajta.citas.compartido.contexto.Contexto;
import bo.prollajta.citas.compartido.contexto.Transacciones;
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
                        "verificacion_email", "especialidad", "plan", "plan_funcion", "scheduled_tasks", "flyway_schema_history");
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
