package bo.prollajta.citas.profesionales;

import static org.assertj.core.api.Assertions.assertThat;

import bo.prollajta.pruebas.Navegador;
import bo.prollajta.pruebas.PruebaIntegracion;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.StreamSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/** Criterios de aceptación de 04_PROFESIONALES_SERVICIOS §8 y sus reglas. */
public class ProfesionalesTest extends PruebaIntegracion {

    private static final String PROFESIONALES = "/api/v1/profesionales";
    private static final LocalDate HOY = LocalDate.now(ZoneId.of("America/La_Paz"));
    private static final LocalDate LUNES = HOY.with(TemporalAdjusters.next(java.time.DayOfWeek.MONDAY));

    private UUID clinica;
    private Navegador admin;
    private String sede;

    @BeforeEach
    void entrarAUnaClinicaNueva() {
        empezar("CLINICA", "VIGENTE");
    }

    private void empezar(String plan, String estado) {
        clinica = crearClinica(plan, estado, Duration.ofDays(60));
        admin = entrar(crearMiembro(clinica, "ADMIN"));
        sede = admin.get("/api/v1/sedes").cuerpo().at("/0/id").asString();
    }

    // ---------------------------------------------------------- profesionales

    @Test
    void creaEditaYDesactivaUnProfesionalSinUsuario() {
        String id = crear("Dra. Ana Núñez");
        var creado = admin.get(PROFESIONALES + "/" + id).cuerpo();
        assertThat(creado.get("tieneUsuario").asBoolean()).isFalse();
        assertThat(creado.get("recibeCitas").asBoolean()).isTrue();

        var datos = perfil("Ana Núñez");
        datos.put("biografia", "x".repeat(601));
        assertThat(admin.put(PROFESIONALES + "/" + id, datos).cuerpo().at("/error/detalles/biografia").asString()).isNotEmpty();
        datos.put("biografia", "Atiende niños.");
        datos.put("especialidades", List.of("NO_EXISTE"));
        assertThat(admin.put(PROFESIONALES + "/" + id, datos).estado()).isEqualTo(400);
        datos.put("especialidades", List.of("PEDIATRIA", "MEDICINA_GENERAL"));
        var editado = admin.put(PROFESIONALES + "/" + id, datos);
        assertThat(editado.estado()).as(editado.cruda().body()).isEqualTo(200);
        assertThat(editado.cuerpo().get("especialidades").size()).isEqualTo(2);
        assertThat(admin.put(PROFESIONALES + "/" + id, datos).estado()).as("versión vieja").isEqualTo(409);

        assertThat(admin.post(PROFESIONALES + "/" + id + "/desactivar", Map.of()).estado()).isEqualTo(204);
        assertThat(admin.get(PROFESIONALES + "/" + id).cuerpo().get("recibeCitas").asBoolean()).isFalse();
    }

    @Test
    void elPlanLimitaLosActivosTenganOnoUsuario() throws Exception {
        empezar("PROFESIONAL", "VIGENTE");
        List<Navegador.Respuesta> juntos = aLaVez(List.of(() -> admin.post(PROFESIONALES, perfil("Uno")), () -> admin.post(PROFESIONALES, perfil("Dos"))));
        assertThat(juntos).extracting(Navegador.Respuesta::estado).containsExactlyInAnyOrder(201, 422);
        String id = admin.get(PROFESIONALES).cuerpo().at("/profesionales/0/id").asString();
        admin.post(PROFESIONALES + "/" + id + "/desactivar", Map.of());
        crear("Tres");
        assertThat(admin.post(PROFESIONALES + "/" + id + "/activar", Map.of()).codigo()).isEqualTo("LIMITE_DEL_PLAN");
    }

    /** PLT-08. */
    @Test
    void alBajarDePlanSigueQuienElijaLaClinica() {
        crear("Uno");
        String dos = crear("Dos");
        assertThat(admin.get(PROFESIONALES).cuerpo().get("elegir").isNull()).isTrue();
        superusuario().sql("update suscripcion set estado = 'EN_GRACIA', gracia_hasta = now() + interval '5 days' where organizacion_id = ?").param(clinica).update();
        assertThat(admin.get(PROFESIONALES).cuerpo().get("elegir").asInt()).isEqualTo(1);
        assertThat(reciben()).as("durante la gracia nada cambia").containsExactly("Uno", "Dos");
        assertThat(admin.put(PROFESIONALES + "/preferentes", Map.of("profesionales", List.of(dos, UUID.randomUUID()))).estado()).isEqualTo(400);
        assertThat(admin.put(PROFESIONALES + "/preferentes", Map.of("profesionales", List.of(dos))).estado()).isEqualTo(204);
        superusuario().sql("update suscripcion set plan = 'GRATIS', estado = 'GRATIS', fin = null, gracia_hasta = null where organizacion_id = ?").param(clinica).update();
        assertThat(reciben()).containsExactly("Dos");
        assertThat(admin.get(PROFESIONALES).cuerpo().get("profesionales").size()).as("no se borra a nadie").isEqualTo(2);
    }

    /** USR-11: quien acepta recibe el perfil que ya tenía agenda. */
    @Test
    void invitarVinculaUnPerfilYaCreado() {
        String id = crear("Luis Vargas");
        String email = UUID.randomUUID() + "@prueba.test";
        var invitacion = Map.of("email", email, "roles", List.of("PROFESIONAL"), "profesionalId", id);
        assertThat(admin.post("/api/v1/equipo/invitaciones", invitacion).estado()).isEqualTo(201);
        assertThat(admin.post("/api/v1/equipo/invitaciones", Map.of("email", "otro-" + email, "roles", List.of("PROFESIONAL"), "profesionalId", id))
                .cuerpo().at("/error/detalles/profesionalId").asString()).isNotEmpty();
        String texto = correos.para(email).getLast().texto();
        String token = texto.substring(texto.indexOf("invitacion#") + 11).split("\\s")[0];
        assertThat(navegador().post("/api/v1/auth/invitacion/aceptar",
                Map.of("token", token, "nombre", "Luis", "apellido", "Vargas", "password", PASSWORD)).estado()).isEqualTo(204);

        Navegador luis = navegador();
        luis.login(email, PASSWORD);
        var suyo = luis.get(PROFESIONALES + "/" + id).cuerpo();
        assertThat(suyo.get("soyYo").asBoolean()).isTrue();
        assertThat(suyo.get("nombrePublico").asString()).isEqualTo("Luis Vargas");

        // Lo suyo sí; lo de un colega no existe para él.
        String colega = crear("Ana Rojas");
        assertThat(luis.put(PROFESIONALES + "/" + id + "/horario-semanal", horario(null, 1, bloque(1, "09:00", "12:00"))).estado()).isEqualTo(200);
        assertThat(luis.put(PROFESIONALES + "/" + colega + "/horario-semanal", horario(null, 1)).estado()).isEqualTo(404);
        assertThat(luis.get(PROFESIONALES + "/" + colega + "/disponibilidad-efectiva?desde=" + LUNES).estado()).isEqualTo(404);
        assertThat(luis.get(PROFESIONALES + "/" + colega + "/excepciones").estado()).isEqualTo(404);
        assertThat(luis.post(PROFESIONALES + "/" + id + "/desactivar", Map.of()).estado()).isEqualTo(403);
    }

    // ---------------------------------------------------------------- horarios

    @Test
    void elHorarioSeGuardaSeCorrigeYSePublicaAFuturo() {
        String id = crear("Ana");
        String ruta = PROFESIONALES + "/" + id + "/horario-semanal";
        var bloques = new ArrayList<Map<String, Object>>();
        for (int dia = 1; dia <= 5; dia++) {
            bloques.add(bloque(dia, "09:00", "13:00"));
            bloques.add(bloque(dia, "15:00", "19:00"));
        }
        bloques.add(bloque(6, "09:00", "12:00"));
        assertThat(admin.put(ruta, Map.of("bloques", bloques, "version", 1)).cuerpo().at("/horarios/0/bloques").size()).isEqualTo(11);
        assertThat(admin.put(ruta, Map.of("bloques", bloques, "version", 1)).estado()).as("versión vieja").isEqualTo(409);

        var cruzado = admin.put(ruta, horario(null, 2, bloque(2, "09:00", "13:00"), bloque(2, "12:00", "15:00")));
        assertThat(cruzado.cuerpo().at("/error/detalles/bloques").asString()).isEqualTo("El martes 09:00–13:00 se cruza con 12:00–15:00.");
        assertThat(admin.put(ruta, horario(HOY.minusDays(1), 2)).estado()).isEqualTo(400);

        LocalDate nuevo = LUNES.plusDays(14);
        assertThat(admin.put(ruta, horario(nuevo, 2, bloque(1, "08:00", "10:00"))).cuerpo().get("horarios").size()).isEqualTo(2);
        assertThat(semana(id, LUNES).getFirst()).isEqualTo("09:00-13:00 15:00-19:00");
        assertThat(semana(id, nuevo).getFirst()).isEqualTo("08:00-10:00");
        assertThat(admin.delete(ruta + "/" + nuevo).estado()).isEqualTo(204);
        assertThat(admin.delete(ruta + "/" + HOY).estado()).as("el vigente no se descarta").isEqualTo(404);
        assertThat(semana(id, nuevo).getFirst()).isEqualTo("09:00-13:00 15:00-19:00");
    }

    /** PRO-15. */
    @Test
    void entreDosSedesHaceFaltaTiempoDeTraslado() {
        String otra = admin.post("/api/v1/sedes", sede("Norte")).cuerpo().get("id").asString();
        String ruta = PROFESIONALES + "/" + crear("Ana") + "/horario-semanal";
        var norte = new HashMap<>(bloque(1, "12:15", "14:00"));
        norte.put("sedeId", otra);
        assertThat(admin.put(ruta, horario(null, 1, bloque(1, "09:00", "12:00"), norte)).estado()).isEqualTo(400);
        norte.put("inicio", "12:30");
        assertThat(admin.put(ruta, horario(null, 1, bloque(1, "09:00", "12:00"), norte)).estado()).isEqualTo(200);
        assertThat(admin.post("/api/v1/sedes/" + otra + "/desactivar", Map.of()).codigo()).isEqualTo("SEDE_CON_HORARIOS");
    }

    @Test
    void vacacionesHorasExtraYCierresCambianLaSemana() {
        String id = crear("Ana");
        admin.put(PROFESIONALES + "/" + id + "/horario-semanal", horario(null, 1, bloque(1, "09:00", "13:00"), bloque(2, "09:00", "13:00")));
        // Lejos de cualquier feriado cargado, para que la prueba no dependa del día en que corre.
        superusuario().sql("insert into feriado_trabajado select ?, id from feriado").param(clinica).update();
        String excepciones = PROFESIONALES + "/" + id + "/excepciones";

        assertThat(admin.post(excepciones, excepcion("BLOQUEO", LUNES + "T00:00", LUNES.plusDays(1) + "T00:00", null)).estado()).isEqualTo(201);
        assertThat(admin.post(excepciones, excepcion("HORARIO_EXTRA", LUNES.plusDays(5) + "T09:00", LUNES.plusDays(5) + "T11:00", sede)).estado()).isEqualTo(201);
        assertThat(admin.post(excepciones, excepcion("HORARIO_EXTRA", LUNES.plusDays(5) + "T10:00", LUNES.plusDays(5) + "T12:00", sede)).estado()).as("dos extras cruzados").isEqualTo(400);
        assertThat(admin.post(excepciones, excepcion("HORARIO_EXTRA", LUNES.plusDays(1) + "T12:00", LUNES.plusDays(1) + "T15:00", sede)).estado()).as("ya atiende").isEqualTo(400);
        assertThat(admin.post(excepciones, excepcion("BLOQUEO", HOY.minusDays(3) + "T00:00", HOY.minusDays(2) + "T00:00", null)).estado()).as("pasado").isEqualTo(400);
        assertThat(admin.post(excepciones, excepcion("BLOQUEO", LUNES + "T10:00", LUNES + "T09:00", null)).estado()).isEqualTo(400);
        assertThat(semana(id, LUNES)).containsExactly("", "09:00-13:00", "", "", "", "09:00-11:00", "");

        assertThat(admin.post("/api/v1/cierres", excepcion(null, LUNES.plusDays(1) + "T11:00", LUNES.plusDays(1) + "T23:00", null)).estado()).isEqualTo(201);
        assertThat(semana(id, LUNES).get(1)).isEqualTo("09:00-11:00");
        String cierre = admin.get("/api/v1/cierres").cuerpo().at("/0/id").asString();
        assertThat(admin.delete(excepciones + "/" + cierre).estado()).as("un cierre general no es de un profesional").isEqualTo(404);
        assertThat(admin.delete("/api/v1/cierres/" + cierre).estado()).isEqualTo(204);
        for (var e : admin.get(excepciones).cuerpo()) {
            assertThat(admin.delete(excepciones + "/" + e.get("id").asString()).estado()).isEqualTo(204);
        }
        assertThat(semana(id, LUNES).getFirst()).isEqualTo("09:00-13:00");
    }

    /** PRO-17: Viernes Santo de 2027. */
    @Test
    void enFeriadoNoSeAtiendeSalvoQueLaClinicaLoIndique() {
        String id = crear("Ana");
        LocalDate viernes = LocalDate.of(2027, 3, 26);
        if (viernes.isBefore(HOY)) {
            return;
        }
        admin.put(PROFESIONALES + "/" + id + "/horario-semanal", horario(null, 1, bloque(5, "09:00", "13:00")));
        assertThat(semana(id, viernes).getFirst()).isEmpty();
        assertThat(admin.post(PROFESIONALES + "/" + id + "/excepciones", excepcion("HORARIO_EXTRA", viernes + "T15:00", viernes + "T17:00", sede))
                .cuerpo().at("/error/detalles/inicio").asString()).contains("Viernes Santo");

        var feriados = admin.get("/api/v1/feriados?anio=2027").cuerpo();
        assertThat(textos(feriados, "nombre")).contains("Aniversario de Oruro").doesNotContain("Aniversario de La Paz");
        int santo = StreamSupport.stream(feriados.spliterator(), false).filter(f -> f.get("nombre").asString().equals("Viernes Santo")).findFirst().orElseThrow().get("id").asInt();
        assertThat(admin.put("/api/v1/feriados/" + santo, Map.of("atiende", true)).estado()).isEqualTo(204);
        assertThat(semana(id, viernes).getFirst()).isEqualTo("09:00-13:00");
        assertThat(admin.put("/api/v1/feriados/999999", Map.of("atiende", true)).estado()).isEqualTo(404);
    }

    // --------------------------------------------------------- sedes y servicios

    @Test
    void lasSedesRespetanElPlanYSiempreQuedaUna() {
        empezar("PROFESIONAL", "VIGENTE");
        assertThat(admin.post("/api/v1/sedes/" + sede + "/desactivar", Map.of()).codigo()).isEqualTo("ULTIMA_SEDE");
        String norte = admin.post("/api/v1/sedes", sede("Norte")).cuerpo().get("id").asString();
        assertThat(admin.post("/api/v1/sedes", sede("Sur")).codigo()).isEqualTo("LIMITE_DEL_PLAN");
        assertThat(admin.post("/api/v1/sedes/" + norte + "/desactivar", Map.of()).estado()).isEqualTo(204);
        var datos = sede("Centro");
        datos.put("latitud", -17.39351234);
        assertThat(admin.put("/api/v1/sedes/" + sede, datos).estado()).as("falta la longitud").isEqualTo(400);
        datos.put("longitud", -66.1571);
        datos.put("whatsapp", "71234567");
        var guardada = admin.put("/api/v1/sedes/" + sede, datos).cuerpo();
        assertThat(guardada.get("whatsapp").asString()).isEqualTo("+59171234567");
        assertThat(guardada.get("latitud").asDouble()).isEqualTo(-17.393512);
    }

    @Test
    void lasPlantillasCreanServiciosQueLuegoSeAjustanPorProfesional() {
        String id = crear("Ana");
        var limpieza = StreamSupport.stream(admin.get("/api/v1/servicios/plantillas").cuerpo().spliterator(), false)
                .filter(p -> p.get("nombre").asString().equals("Limpieza dental")).findFirst().orElseThrow().get("id").asInt();
        for (int i = 0; i < 2; i++) {
            assertThat(admin.post("/api/v1/servicios/desde-plantillas", Map.of("plantillas", List.of(limpieza), "profesionales", List.of(id))).estado()).isEqualTo(201);
        }
        var servicios = admin.get("/api/v1/servicios").cuerpo();
        assertThat(servicios.size()).as("no se repite").isEqualTo(1);
        var servicio = servicios.get(0);
        assertThat(servicio.get("duracionMin").asInt()).isEqualTo(45);
        assertThat(servicio.get("bufferDespuesMin").asInt()).isEqualTo(10);
        assertThat(servicio.at("/profesionales/0").asString()).isEqualTo(id);
        String servicioId = servicio.get("id").asString();

        assertThat(admin.post("/api/v1/servicios", Map.of("servicio", servicio("LIMPIEZA dental"), "profesionales", List.of()))
                .cuerpo().at("/error/detalles/nombre").asString()).isNotEmpty();
        assertThat(admin.put("/api/v1/servicios/" + servicioId, servicio("Limpieza")).estado()).isEqualTo(204);
        assertThat(admin.put("/api/v1/servicios/" + servicioId, servicio("Limpieza")).estado()).isEqualTo(409);

        assertThat(admin.put(PROFESIONALES + "/" + id + "/servicios", Map.of("servicios", List.of(Map.of("servicioId", servicioId, "precioCentavos", 25000)))).estado()).isEqualTo(204);
        assertThat(admin.get(PROFESIONALES + "/" + id + "/servicios").cuerpo().at("/servicios/0/precioCentavos").asInt()).isEqualTo(25000);
        assertThat(admin.post("/api/v1/servicios/" + servicioId + "/desactivar", Map.of()).estado()).isEqualTo(204);
        assertThat(admin.get("/api/v1/servicios").cuerpo().at("/0/activo").asBoolean()).isFalse();
    }

    /** PLT-03: los pasos se completan solos. */
    @Test
    void elAsistenteSabeQueFalta() {
        assertThat(admin.get("/api/v1/inicio").cuerpo().toString()).doesNotContain("true");
        admin.put("/api/v1/sedes/" + sede, sede("Centro"));
        String id = crear("Ana");
        admin.post("/api/v1/servicios", Map.of("servicio", servicio("Consulta"), "profesionales", List.of(id)));
        admin.put(PROFESIONALES + "/" + id + "/horario-semanal", horario(null, 1, bloque(1, "09:00", "12:00")));
        assertThat(admin.get("/api/v1/inicio").cuerpo().toString()).doesNotContain("false");
    }

    // ---------------------------------------------------------------- ayudas

    private String crear(String nombre) {
        var r = admin.post(PROFESIONALES, perfil(nombre));
        assertThat(r.estado()).isEqualTo(201);
        return r.cuerpo().get("id").asString();
    }

    public static Map<String, Object> perfil(String nombre) {
        return new HashMap<>(Map.of("nombrePublico", nombre, "especialidades", List.of("PEDIATRIA"), "idiomas", List.of("Español", "Quechua"),
                "visibleOnline", true, "aceptaNuevosPacientes", true, "version", 1));
    }

    public static Map<String, Object> sede(String nombre) {
        return new HashMap<>(Map.of("nombre", nombre, "direccion", "Calle 1", "ciudad", "Oruro", "departamento", "ORURO", "version", 1));
    }

    public static Map<String, Object> servicio(String nombre) {
        return new HashMap<>(Map.of("nombre", nombre, "duracionMin", 30, "bufferAntesMin", 0, "bufferDespuesMin", 0, "mostrarPrecio", true,
                "modalidad", "PRESENCIAL", "visibleOnline", true, "soloPacientesExistentes", false, "nombreSensible", false, "version", 1));
    }

    private Map<String, Object> bloque(int dia, String inicio, String fin) {
        return Map.of("sedeId", sede, "dia", dia, "inicio", inicio, "fin", fin, "modalidad", "AMBAS", "servicios", List.of());
    }

    @SafeVarargs
    private static Map<String, Object> horario(LocalDate desde, int version, Map<String, Object>... bloques) {
        var h = new HashMap<String, Object>(Map.of("bloques", List.of(bloques), "version", version));
        h.put("desde", desde);
        return h;
    }

    private static Map<String, Object> excepcion(String tipo, String inicio, String fin, String sede) {
        var e = new HashMap<String, Object>(Map.of("inicio", inicio, "fin", fin));
        e.put("tipo", tipo);
        e.put("sedeId", sede);
        return e;
    }

    private List<String> semana(String id, LocalDate desde) {
        var r = admin.get(PROFESIONALES + "/" + id + "/disponibilidad-efectiva?desde=" + desde);
        assertThat(r.estado()).isEqualTo(200);
        return StreamSupport.stream(r.cuerpo().spliterator(), false).map(d -> String.join(" ", StreamSupport.stream(d.get("tramos").spliterator(), false)
                .map(t -> t.get("inicio").asString() + "-" + t.get("fin").asString()).toList())).toList();
    }

    private List<String> reciben() {
        return StreamSupport.stream(admin.get(PROFESIONALES).cuerpo().get("profesionales").spliterator(), false)
                .filter(p -> p.get("recibeCitas").asBoolean()).map(p -> p.get("nombrePublico").asString()).toList();
    }

    private static List<String> textos(JsonNode lista, String campo) {
        return StreamSupport.stream(lista.spliterator(), false).map(n -> n.get(campo).asString()).toList();
    }
}
