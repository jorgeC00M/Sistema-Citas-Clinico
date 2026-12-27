package bo.prollajta.citas.plataforma;

import static org.assertj.core.api.Assertions.assertThat;

import bo.prollajta.citas.plataforma.aplicacion.RevisarSuscripciones;
import bo.prollajta.pruebas.Navegador;
import bo.prollajta.pruebas.PruebaIntegracion;
import java.time.Duration;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.json.JsonMapper;

/** Los datos de la clínica, su plan y lo que hace el superadministrador. */
class PlataformaTest extends PruebaIntegracion {

    private static final String PLATAFORMA = "/api/v1/plataforma/organizaciones/";
    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1a, '\n', 1, 2, 3};
    private static final Map<String, String> PAGO = Map.of("plan", "CLINICA", "periodo", "MENSUAL", "metodo", "QR", "referencia", "123");

    @Autowired private RevisarSuscripciones revisar;

    // ------------------------------------------------------------- suscripción

    /** CP-PLA-01, con la tarea real. */
    @Test
    void conUnPagoEnRevisionNoBajaAGratisYAlertaAlSuperadmin() {
        UUID clinica = crearClinica("CLINICA", "VIGENTE", Duration.ofHours(1));
        reloj.adelantar(Duration.ofHours(2));
        revisar.ejecutar();
        assertThat(estado(clinica)).isEqualTo("EN_GRACIA");

        reloj.adelantar(Duration.ofDays(6));
        Navegador admin = entrar(crearMiembro(clinica, "ADMIN"));
        assertThat(admin.subir("POST", "/api/v1/suscripcion/pagos", PAGO, PNG).estado()).isEqualTo(201);
        reloj.adelantar(Duration.ofDays(2));
        correos.para("soporte@prollajta.test");
        revisar.ejecutar();
        revisar.ejecutar();

        assertThat(estado(clinica)).isEqualTo("EN_GRACIA");
        assertThat(correos.para("soporte@prollajta.test").stream().filter(c -> c.asunto().startsWith("Pago sin revisar"))).hasSize(1);

        UUID pago = pagoDe(clinica);
        assertThat(entrarComoSoporte().post(PLATAFORMA + clinica + "/pagos/" + pago + "/confirmar", Map.of()).estado()).isEqualTo(204);
        assertThat(estado(clinica)).isEqualTo("VIGENTE");
    }

    @Test
    void venceSinPagarYPasaAGratisSinRepetirAvisos() {
        UUID clinica = crearClinica("PROFESIONAL", "EN_PRUEBA", hastaElFinalDelDia(30));
        for (int dia = 0; dia <= 31; dia++) {
            revisar.ejecutar();
            revisar.ejecutar();
            reloj.adelantar(Duration.ofDays(1));
        }
        assertThat(estado(clinica)).isEqualTo("GRATIS");
        assertThat(correos.para(correoDe(clinica))).extracting("asunto").hasSize(5).last().isEqualTo("Ahora tienes el plan Gratis");
        assertThat(superusuario().sql("select count(*) from auditoria where organizacion_id = ? and accion = 'SUSCRIPCION_VENCIDA'")
                .param(clinica).query(Integer.class).single()).isEqualTo(1);
    }

    /** CP-PLA-02 (lo que existe en M1) y CP-PLA-03. */
    @Test
    void suspenderBloqueaAltasPeroNoElTrabajoNiLaPrueba() {
        UUID clinica = crearClinica("PROFESIONAL", "EN_PRUEBA", Duration.ofDays(20));
        Navegador admin = entrar(crearMiembro(clinica, "ADMIN"));
        Navegador soporte = entrarComoSoporte();
        var antes = suscripcion(clinica);

        assertThat(soporte.post(PLATAFORMA + clinica + "/suspender", Map.of("motivo", "")).estado()).isEqualTo(400);
        assertThat(soporte.post(PLATAFORMA + clinica + "/suspender", Map.of("motivo", "Datos falsos")).estado()).isEqualTo(204);
        assertThat(admin.get("/api/v1/organizacion/situacion").cuerpo().get("estado").asString()).isEqualTo("SUSPENDIDA");
        assertThat(admin.get("/api/v1/equipo").estado()).isEqualTo(200);
        var invitar = admin.post("/api/v1/equipo/invitaciones", Map.of("email", "x@prueba.test", "roles", List.of("RECEPCION")));
        assertThat(invitar.codigo()).isEqualTo("CLINICA_SUSPENDIDA");
        assertThat(correos.para(correoDe(clinica)).getLast().texto()).contains("Datos falsos");
        assertThat(soporte.post(PLATAFORMA + clinica + "/suspender", Map.of("motivo", "otra vez")).estado()).isEqualTo(409);

        assertThat(soporte.post(PLATAFORMA + clinica + "/reactivar", Map.of()).estado()).isEqualTo(204);
        assertThat(suscripcion(clinica)).isEqualTo(antes);
        assertThat(admin.get("/api/v1/auditoria").cruda().body()).contains("CLINICA_SUSPENDIDA", "Soporte de ProLlajta");
    }

    @Test
    void elPagoSeRegistraUnaVezYElMontoLoPoneElSistema() throws Exception {
        UUID clinica = crearClinica("GRATIS", "GRATIS", null);
        Navegador admin = entrar(crearMiembro(clinica, "ADMIN"));
        var dobleClic = aLaVez(List.<Callable<Navegador.Respuesta>>of(
                () -> admin.subir("POST", "/api/v1/suscripcion/pagos", PAGO, PNG),
                () -> admin.subir("POST", "/api/v1/suscripcion/pagos", PAGO, PNG)));
        assertThat(dobleClic).extracting(Navegador.Respuesta::estado).containsExactlyInAnyOrder(201, 409);
        var vista = admin.get("/api/v1/suscripcion").cuerpo();
        assertThat(vista.at("/pagos").size()).isEqualTo(1);
        assertThat(vista.at("/pagos/0/montoCentavos").asInt()).isEqualTo(35000);

        Navegador soporte = entrarComoSoporte();
        UUID pago = pagoDe(clinica);
        String ruta = PLATAFORMA + clinica + "/pagos/" + pago;
        assertThat(soporte.get(ruta + "/comprobante").cruda().headers().firstValue("Content-Type")).contains("image/png");
        assertThat(soporte.post(ruta + "/rechazar", Map.of("motivo", "No llegó")).estado()).isEqualTo(204);
        assertThat(soporte.post(ruta + "/confirmar", Map.of()).codigo()).isEqualTo("PAGO_RESUELTO");
        assertThat(estado(clinica)).isEqualTo("GRATIS");
        assertThat(admin.get("/api/v1/suscripcion").cuerpo().at("/pagos/0/motivoRechazo").asString()).isEqualTo("No llegó");
    }

    @Test
    void confirmarDosVecesALaVezRenuevaUnaSola() throws Exception {
        UUID clinica = crearClinica("GRATIS", "GRATIS", null);
        entrar(crearMiembro(clinica, "ADMIN")).subir("POST", "/api/v1/suscripcion/pagos", PAGO, PNG);
        Navegador soporte = entrarComoSoporte();
        String ruta = PLATAFORMA + clinica + "/pagos/" + pagoDe(clinica) + "/confirmar";
        assertThat(aLaVez(List.<Callable<Integer>>of(() -> soporte.post(ruta, Map.of()).estado(), () -> soporte.post(ruta, Map.of()).estado())))
                .containsExactlyInAnyOrder(204, 409);
        assertThat(superusuario().sql("select fin < now() + interval '32 days' from suscripcion where organizacion_id = ?")
                .param(clinica).query(Boolean.class).single()).isTrue();
    }

    @Test
    void soloAceptaComprobantesDeVerdad() {
        Navegador admin = entrar(crearMiembro(crearClinica("GRATIS", "GRATIS", null), "ADMIN"));
        var html = admin.subir("POST", "/api/v1/suscripcion/pagos", PAGO, "<script>alert(1)</script>".getBytes());
        assertThat(html.cuerpo().at("/error/detalles/archivo").asString()).contains("imagen o un PDF");
        assertThat(admin.subir("POST", "/api/v1/suscripcion/pagos", PAGO, new byte[7_000_000]).estado()).isEqualTo(413);
        var gratis = new HashMap<>(PAGO);
        gratis.put("plan", "GRATIS");
        assertThat(admin.subir("POST", "/api/v1/suscripcion/pagos", gratis, PNG).estado()).isEqualTo(400);
    }

    @Test
    void elSuperadminBuscaExtiendeYCambiaElPlan() {
        UUID clinica = crearClinica("PROFESIONAL", "EN_PRUEBA", Duration.ofDays(5));
        Navegador soporte = entrarComoSoporte();
        assertThat(soporte.get(PLATAFORMA.substring(0, PLATAFORMA.length() - 1) + "?texto=clinica%20de&ciudad=oruro&estado=ACTIVA&plan=PROFESIONAL&especialidad=PEDIATRIA")
                .cruda().body()).contains(clinica.toString());
        assertThat(soporte.get("/api/v1/plataforma/organizaciones?ciudad=La%20Paz").cruda().body()).doesNotContain(clinica.toString());

        assertThat(soporte.post(PLATAFORMA + clinica + "/extender-prueba", Map.of("dias", 10)).estado()).isEqualTo(204);
        assertThat(soporte.post(PLATAFORMA + clinica + "/cambiar-plan", Map.of("plan", "CLINICA")).estado()).isEqualTo(204);
        var detalle = soporte.get(PLATAFORMA + clinica).cuerpo();
        assertThat(detalle.at("/suscripcion/plan").asString()).isEqualTo("CLINICA");
        assertThat(detalle.at("/suscripcion/estado").asString()).isEqualTo("EN_PRUEBA");
        assertThat(soporte.get(PLATAFORMA + UUID.randomUUID()).estado()).isEqualTo(404);
    }

    @Test
    void laListaDelSuperadminSePagina() {
        for (int i = 0; i < 22; i++) {
            crearClinica("GRATIS", "GRATIS", null);
        }
        Navegador soporte = entrarComoSoporte();
        var primera = soporte.get("/api/v1/plataforma/organizaciones?plan=GRATIS").cuerpo();
        assertThat(primera.get("datos").size()).isEqualTo(20);
        var segunda = soporte.get("/api/v1/plataforma/organizaciones?plan=GRATIS&cursor=" + primera.get("siguienteCursor").asString()).cuerpo();
        assertThat(segunda.at("/datos/0/id").asString()).isNotEqualTo(primera.at("/datos/19/id").asString());
        assertThat(soporte.get("/api/v1/plataforma/organizaciones?cursor=basura").estado()).isEqualTo(400);
    }

    // ------------------------------------------------------------ configuración

    @Test
    void editaLosDatosYDetectaUnaVersionVieja() {
        UUID clinica = crearClinica("CLINICA", "VIGENTE", Duration.ofDays(30));
        Navegador admin = entrar(crearMiembro(clinica, "ADMIN"));
        assertThat(admin.get("/api/v1/organizacion/situacion").cuerpo().get("datosCompletos").asBoolean()).isFalse();
        var datos = datosDe(admin);
        datos.put("nombre", "Clínica Nueva");
        datos.put("telefono", "71234568");
        datos.put("modulos", List.of("ODONTOGRAMA"));
        var guardada = admin.put("/api/v1/organizacion", datos);
        assertThat(guardada.estado()).isEqualTo(200);
        assertThat(guardada.cuerpo().get("telefono").asString()).isEqualTo("+59171234568");
        assertThat(admin.put("/api/v1/organizacion", datos).codigo()).isEqualTo("VERSION_DISTINTA");

        var situacion = admin.get("/api/v1/organizacion/situacion").cuerpo();
        assertThat(situacion.get("datosCompletos").asBoolean()).isTrue();
        assertThat(situacion.at("/modulos/0").asString()).isEqualTo("ODONTOGRAMA");
        superusuario().sql("update suscripcion set plan = 'GRATIS', estado = 'GRATIS', fin = null where organizacion_id = ?").param(clinica).update();
        assertThat(admin.get("/api/v1/organizacion/situacion").cuerpo().get("modulos").isEmpty())
                .as("un módulo se ve solo si también lo permite el plan").isTrue();

        datos.put("telefono", "123");
        assertThat(admin.put("/api/v1/organizacion", datos).cuerpo().at("/error/detalles/telefono").asString()).contains("no es válido");
    }

    @Test
    void laDireccionWebEsUnicaYSeCambiaCada30Dias() {
        Navegador una = entrar(crearMiembro(crearClinica("CLINICA", "VIGENTE", Duration.ofDays(90)), "ADMIN"));
        UUID otraId = crearClinica("CLINICA", "VIGENTE", Duration.ofDays(90));
        Navegador otra = entrar(crearMiembro(otraId, "ADMIN"));
        String original = datosDe(una).get("slug").toString();
        String nueva = "dir-" + UUID.randomUUID();
        assertThat(direccion(una, "Con Espacios").estado()).isEqualTo(400);
        assertThat(direccion(una, "dental-sonrisas").estado()).isEqualTo(400);
        assertThat(direccion(una, nueva).estado()).isEqualTo(200);
        assertThat(direccion(una, nueva + "x").codigo()).isEqualTo("CAMBIO_RECIENTE");
        assertThat(direccion(otra, nueva).estado()).isEqualTo(400);
        assertThat(direccion(otra, original).estado()).as("la anterior sigue reservada").isEqualTo(400);
        assertThat(superusuario().sql("select count(*) from slug_anterior where slug = ?::citext").param(original).query(Integer.class).single()).isEqualTo(1);
        superusuario().sql("update organizacion set slug_cambiado_en = now() - interval '31 days' where slug = ?::citext").param(nueva).update();
        assertThat(direccion(una, original).estado()).as("puede recuperar la suya").isEqualTo(200);
    }

    @Test
    void elLogoSeGuardaSeVeYSeQuita() {
        UUID clinica = crearClinica("GRATIS", "GRATIS", null);
        Navegador admin = entrar(crearMiembro(clinica, "ADMIN"));
        assertThat(admin.subir("PUT", "/api/v1/organizacion/logo", null, "%PDF-1.7".getBytes()).estado()).isEqualTo(400);
        assertThat(admin.subir("PUT", "/api/v1/organizacion/logo", null, PNG).estado()).isEqualTo(204);
        assertThat(admin.subir("PUT", "/api/v1/organizacion/logo", null, PNG).estado()).isEqualTo(204);
        assertThat(superusuario().sql("select count(*) from archivo where organizacion_id = ?").param(clinica).query(Integer.class).single())
                .as("el anterior se borra").isEqualTo(1);
        assertThat(entrar(crearMiembro(clinica, "RECEPCION")).get("/api/v1/organizacion/logo").estado()).isEqualTo(200);
        assertThat(admin.delete("/api/v1/organizacion/logo").estado()).isEqualTo(204);
        assertThat(admin.get("/api/v1/organizacion/logo").estado()).isEqualTo(404);
    }

    @Test
    void lasReglasTienenLimitesYQuedanEnLaAuditoria() {
        UUID clinica = crearClinica("GRATIS", "GRATIS", null);
        Navegador admin = entrar(crearMiembro(clinica, "ADMIN"));
        Map<String, Object> reglas = mapa(admin.get("/api/v1/organizacion/reglas"));
        assertThat(reglas).containsEntry("anticipacionMinimaMin", 120).containsEntry("formatoHora", "H24");
        reglas.put("cancelacionMinimaHoras", 24);
        assertThat(admin.put("/api/v1/organizacion/reglas", reglas).cuerpo().get("version").asInt()).isEqualTo(2);
        assertThat(superusuario().sql("select cambios::text from auditoria where organizacion_id = ? and accion = 'REGLAS_EDITADAS'")
                .param(clinica).query(String.class).single()).isEqualTo("{\"cancelacionMinimaHoras\": {\"antes\": 12, \"despues\": 24}}");
        reglas.put("version", 2);
        reglas.put("intervaloSlotsMin", 7);
        assertThat(admin.put("/api/v1/organizacion/reglas", reglas).estado()).isEqualTo(400);
        reglas.put("anticipacionMaximaDias", 0);
        assertThat(admin.put("/api/v1/organizacion/reglas", reglas).estado()).isEqualTo(400);
    }

    private static Duration hastaElFinalDelDia(int dias) {
        var ahora = ZonedDateTime.now(ZoneId.of("America/La_Paz"));
        return Duration.between(ahora, ahora.toLocalDate().plusDays(dias + 1).atStartOfDay(ahora.getZone())).minusSeconds(1);
    }

    private static Navegador.Respuesta direccion(Navegador admin, String slug) {
        return admin.put("/api/v1/organizacion/direccion-web", Map.of("slug", slug));
    }

    private static Map<String, Object> datosDe(Navegador admin) {
        return mapa(admin.get("/api/v1/organizacion"));
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> mapa(Navegador.Respuesta respuesta) {
        return JsonMapper.shared().convertValue(respuesta.cuerpo(), Map.class);
    }

    private static UUID pagoDe(UUID clinica) {
        return superusuario().sql("select id from pago_suscripcion where organizacion_id = ?").param(clinica).query(UUID.class).single();
    }

    private static String estado(UUID clinica) {
        return superusuario().sql("select estado from suscripcion where organizacion_id = ?").param(clinica).query(String.class).single();
    }

    private static Map<String, Object> suscripcion(UUID clinica) {
        return superusuario().sql("select * from suscripcion where organizacion_id = ?").param(clinica).query().singleRow();
    }
}
