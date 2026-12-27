package bo.prollajta.citas.identidad;

import static org.assertj.core.api.Assertions.assertThat;

import bo.prollajta.citas.profesionales.ProfesionalesTest;
import bo.prollajta.pruebas.Navegador;
import bo.prollajta.pruebas.PruebaIntegracion;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

/** CP-PER-03: rol × endpoint, según 03_USUARIOS_PERMISOS §5. Cada módulo agrega sus filas. */
class PermisosTest extends PruebaIntegracion {

    private static final String ADMIN = "ADMIN";
    private static final String PROFESIONAL = "PROFESIONAL";
    private static final String RECEPCION = "RECEPCION";
    private static final String SUPERADMIN = "SUPERADMIN";
    private static final Set<String> EQUIPO = Set.of(ADMIN, PROFESIONAL, RECEPCION);

    /** Quién puede. "MÉTODO ruta" → roles; los demás reciben 403. */
    private static final Map<String, Set<String>> MATRIZ = new LinkedHashMap<>();

    static {
        MATRIZ.put("GET /api/v1/organizacion/situacion", EQUIPO);
        MATRIZ.put("GET /api/v1/organizacion/logo", EQUIPO);
        for (String soloAdmin : List.of("GET /api/v1/organizacion", "PUT /api/v1/organizacion", "PUT /api/v1/organizacion/direccion-web",
                "PUT /api/v1/organizacion/logo", "DELETE /api/v1/organizacion/logo", "GET /api/v1/organizacion/reglas",
                "PUT /api/v1/organizacion/reglas", "GET /api/v1/suscripcion", "POST /api/v1/suscripcion/pagos", "GET /api/v1/auditoria",
                "GET /api/v1/equipo", "POST /api/v1/equipo/invitaciones", "POST /api/v1/equipo/invitaciones/{id}/reenviar",
                "DELETE /api/v1/equipo/invitaciones/{id}", "PUT /api/v1/equipo/miembros/{id}/roles",
                "POST /api/v1/equipo/miembros/{id}/suspender", "POST /api/v1/equipo/miembros/{id}/reactivar")) {
            MATRIZ.put(soloAdmin, Set.of(ADMIN));
        }
        for (String equipo : List.of("GET /sedes", "GET /profesionales", "GET /profesionales/{id}", "GET /profesionales/{id}/foto",
                "GET /servicios", "GET /profesionales/{id}/servicios", "GET /feriados", "GET /profesionales/{id}/horario-semanal",
                "GET /profesionales/{id}/excepciones", "POST /profesionales/{id}/excepciones",
                "DELETE /profesionales/{id}/excepciones/{excepcionId}", "GET /profesionales/{id}/disponibilidad-efectiva")) {
            MATRIZ.put(equipo.replace(" ", " /api/v1"), EQUIPO);
        }
        for (String quienAtiende : List.of("PUT /{id}", "PUT /{id}/foto", "DELETE /{id}/foto", "PUT /{id}/horario-semanal",
                "DELETE /{id}/horario-semanal/{desde}")) {
            MATRIZ.put(quienAtiende.replace(" ", " /api/v1/profesionales"), Set.of(ADMIN, PROFESIONAL));
        }
        for (String soloAdmin : List.of("POST /sedes", "PUT /sedes/{id}", "POST /sedes/{id}/desactivar", "POST /sedes/{id}/activar",
                "GET /inicio", "POST /profesionales", "PUT /profesionales/preferentes", "POST /profesionales/{id}/desactivar",
                "POST /profesionales/{id}/activar", "PUT /profesionales/{id}/servicios", "GET /servicios/plantillas", "POST /servicios",
                "POST /servicios/desde-plantillas", "PUT /servicios/{id}", "POST /servicios/{id}/desactivar", "POST /servicios/{id}/activar",
                "PUT /feriados/{id}", "GET /cierres", "POST /cierres", "DELETE /cierres/{id}")) {
            MATRIZ.put(soloAdmin.replace(" ", " /api/v1"), Set.of(ADMIN));
        }
        for (String soporte : List.of("GET ", "GET /{id}", "GET /{id}/pagos/{pagoId}/comprobante", "POST /{id}/pagos/{pagoId}/confirmar",
                "POST /{id}/pagos/{pagoId}/rechazar", "POST /{id}/extender-prueba", "POST /{id}/cambiar-plan", "POST /{id}/suspender",
                "POST /{id}/reactivar")) {
            MATRIZ.put(soporte.replace(" ", " /api/v1/plataforma/organizaciones"), Set.of(SUPERADMIN));
        }
    }

    /** Para cualquiera con sesión o sin ella; no dependen del rol. */
    private static final Set<String> SIN_ROL = Set.of("GET /api/v1/yo", "GET /api/v1/catalogos/especialidades");

    @Autowired @Qualifier("requestMappingHandlerMapping") private RequestMappingHandlerMapping rutas;

    @Test
    void cadaRolPuedeSoloLoSuyo() {
        UUID clinica = crearClinica("CLINICA", "VIGENTE", Duration.ofDays(30));
        Map<String, Navegador> sesiones = Map.of(
                ADMIN, entrar(crearMiembro(clinica, ADMIN)),
                PROFESIONAL, entrar(crearMiembro(clinica, PROFESIONAL)),
                RECEPCION, entrar(crearMiembro(clinica, RECEPCION)),
                SUPERADMIN, entrarComoSoporte(),
                "SIN_CLINICA", entrar(crearUsuario()));
        var errores = new ArrayList<String>();
        MATRIZ.forEach((endpoint, permitidos) -> sesiones.forEach((rol, navegador) -> {
            int estado = pedir(navegador, endpoint);
            if ((estado == 403) == permitidos.contains(rol)) {
                errores.add(rol + " → " + endpoint + ": " + estado);
            }
        }));
        assertThat(errores).isEmpty();
        MATRIZ.keySet().forEach(e -> assertThat(pedir(navegador(), e)).as("sin sesión: " + e).isEqualTo(401));
    }

    @Test
    void ningunEndpointQuedaFueraDeLaMatriz() {
        var faltan = new HashSet<String>();
        rutas.getHandlerMethods().forEach((ruta, metodo) -> {
            if (metodo.getBeanType().getPackageName().startsWith("bo.prollajta")) {
                ruta.getPatternValues().forEach(p -> ruta.getMethodsCondition().getMethods().forEach(m -> faltan.add(m + " " + p)));
            }
        });
        faltan.removeAll(MATRIZ.keySet());
        faltan.removeAll(SIN_ROL);
        faltan.removeIf(e -> e.contains("/api/v1/auth/") || e.contains("/descuidada"));
        assertThat(faltan).isEmpty();
    }

    @Test
    void quitarElPermisoDeSuperadminCortaSuSesion() {
        Persona persona = crearUsuario();
        superusuario().sql("update usuario set superadmin = true where id = ?").param(persona.id()).update();
        Navegador soporte = entrar(persona);
        assertThat(soporte.get("/api/v1/plataforma/organizaciones").estado()).isEqualTo(200);
        superusuario().sql("update usuario set superadmin = false where id = ?").param(persona.id()).update();
        soporte.renovar();
        assertThat(soporte.get("/api/v1/plataforma/organizaciones").estado()).isEqualTo(403);
    }

    /** Datos correctos de cada endpoint que los pide: la validación va antes que el permiso y daría 400. */
    private static final Map<String, Object> CUERPOS = Map.ofEntries(
            Map.entry("/organizacion", Map.ofEntries(Map.entry("nombre", "X"), Map.entry("tipo", "CLINICA"), Map.entry("perfil", "MEDICO"),
                    Map.entry("especialidad", "PEDIATRIA"), Map.entry("ciudad", "Oruro"), Map.entry("telefono", "71234567"),
                    Map.entry("email", "x@prueba.test"), Map.entry("modulos", List.of()), Map.entry("version", 999))),
            Map.entry("/direccion-web", Map.of("slug", "permisos-test")),
            Map.entry("/reglas", Map.ofEntries(Map.entry("reservaOnlineActiva", false), Map.entry("anticipacionMinimaMin", 60),
                    Map.entry("anticipacionMaximaDias", 30), Map.entry("intervaloSlotsMin", 15), Map.entry("requiereAprobacion", false),
                    Map.entry("respuestaSolicitudHoras", 12), Map.entry("respuestaMinimaAntesHoras", 2), Map.entry("cancelacionMinimaHoras", 12),
                    Map.entry("maxReprogramaciones", 2), Map.entry("bloqueoTrasInasistencias", 3), Map.entry("accionBloqueo", "EXIGIR_ADELANTO"),
                    Map.entry("formatoHora", "H24"), Map.entry("trasladoMinimoMin", 30), Map.entry("version", 999))),
            Map.entry("/pagos", Map.of("plan", "CLINICA", "periodo", "MENSUAL", "metodo", "QR")),
            Map.entry("/invitaciones", Map.of("email", "permisos@prueba.test", "roles", List.of("RECEPCION"))),
            Map.entry("/sedes", ProfesionalesTest.sede("X")), Map.entry("/profesionales", ProfesionalesTest.perfil("X")),
            Map.entry("/preferentes", Map.of("profesionales", List.of())),
            Map.entry("/horario-semanal", Map.of("bloques", List.of(), "version", 1)),
            Map.entry("/excepciones", Map.of("tipo", "BLOQUEO", "inicio", "2099-01-01T00:00", "fin", "2099-01-02T00:00")),
            Map.entry("/cierres", Map.of("inicio", "2099-01-01T00:00", "fin", "2099-01-02T00:00")),
            Map.entry("/servicios", Map.of("servicio", ProfesionalesTest.servicio("X"), "profesionales", List.of(), "servicios", List.of())),
            Map.entry("/desde-plantillas", Map.of("plantillas", List.of(101), "profesionales", List.of())),
            Map.entry("/roles", Map.of("roles", List.of("RECEPCION"))),
            Map.entry("/rechazar", Map.of("motivo", "x")), Map.entry("/suspender", Map.of("motivo", "x")),
            Map.entry("/extender-prueba", Map.of("dias", 1)), Map.entry("/cambiar-plan", Map.of("plan", "CLINICA")));

    /** Los identificadores son al azar: quien tiene permiso recibe 404 y no cambia nada de otros. */
    private static int pedir(Navegador navegador, String endpoint) {
        String[] partes = endpoint.split(" ");
        String ruta = partes[1].replace("feriados/{id}", "feriados/999999").replace("{desde}", "2099-01-01")
                .replaceAll("\\{\\w+}", UUID.randomUUID().toString());
        Object cuerpo = partes[1].endsWith("/profesionales/{id}") ? ProfesionalesTest.perfil("X")
                : partes[1].endsWith("/sedes/{id}") ? ProfesionalesTest.sede("X")
                : partes[1].endsWith("/servicios/{id}") ? ProfesionalesTest.servicio("X")
                : partes[1].endsWith("/feriados/{id}") ? Map.of("atiende", true)
                : CUERPOS.getOrDefault(ruta.substring(ruta.lastIndexOf('/')), Map.of());
        ruta += ruta.endsWith("/feriados") ? "?anio=2027" : ruta.endsWith("-efectiva") ? "?desde=2027-01-04" : "";
        return switch (partes[0]) {
            case "GET" -> navegador.get(ruta).estado();
            case "DELETE" -> navegador.delete(ruta).estado();
            case "PUT" -> ruta.endsWith("/logo") || ruta.endsWith("/foto") ? navegador.subir("PUT", ruta, null, new byte[] {1}).estado()
                    : navegador.put(ruta, cuerpo).estado();
            default -> ruta.endsWith("/pagos") ? navegador.subir("POST", ruta, cuerpo, new byte[] {1}).estado()
                    : navegador.post(ruta, cuerpo).estado();
        };
    }
}
