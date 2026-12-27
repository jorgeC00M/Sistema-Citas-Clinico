package bo.prollajta.citas.plataforma.aplicacion;

import bo.prollajta.citas.auditoria.Auditoria;
import bo.prollajta.citas.compartido.contexto.Contexto;
import bo.prollajta.citas.compartido.contexto.Transacciones;
import bo.prollajta.citas.mensajeria.Correos;
import bo.prollajta.citas.plataforma.datos.ClinicaRepositorio;
import bo.prollajta.citas.plataforma.datos.SuscripcionRepositorio;
import bo.prollajta.citas.plataforma.dominio.Clinica;
import bo.prollajta.citas.plataforma.dominio.Pago;
import bo.prollajta.citas.plataforma.dominio.Suscripcion;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/** Avisa los vencimientos y aplica la gracia y la baja a Gratis (PLT-07, PLT-08). Repetirlo no tiene efecto. */
@Service
public class RevisarSuscripciones {

    private static final Logger log = LoggerFactory.getLogger(RevisarSuscripciones.class);
    private static final Duration ALERTA_DE_PAGO = Duration.ofHours(24);
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final Transacciones transacciones;
    private final ClinicaRepositorio clinicas;
    private final SuscripcionRepositorio suscripciones;
    private final Auditoria auditoria;
    private final Correos correos;
    private final Clock reloj;
    private final String appUrl;
    private final String correoAlertas;

    RevisarSuscripciones(Transacciones transacciones, ClinicaRepositorio clinicas, SuscripcionRepositorio suscripciones,
            Auditoria auditoria, Correos correos, Clock reloj, @Value("${app.url}") String appUrl,
            @Value("${app.correo-alertas}") String correoAlertas) {
        this.transacciones = transacciones;
        this.clinicas = clinicas;
        this.suscripciones = suscripciones;
        this.auditoria = auditoria;
        this.correos = correos;
        this.reloj = reloj;
        this.appUrl = appUrl;
        this.correoAlertas = correoAlertas;
    }

    /** Cada clínica en su propia transacción: si una falla, las demás siguen. */
    public void ejecutar() {
        for (UUID id : suscripciones.porRevisar(reloj.instant())) {
            try {
                transacciones.hacerEn(Contexto.de(id, null), () -> revisar(id));
            } catch (RuntimeException e) {
                log.error("No se pudo revisar la suscripción de la clínica {}: {}", id, e.getClass().getSimpleName());
            }
        }
    }

    private void revisar(UUID id) {
        var ahora = reloj.instant();
        var actual = suscripciones.bloquear(id);
        var clinica = clinicas.leer(id);
        var enRevision = suscripciones.enRevision(id);
        enRevision.ifPresent(pago -> alertarSiTarda(clinica, pago, ahora));

        var nueva = actual.alDia(ahora, enRevision.isPresent());
        if (nueva.estado() != actual.estado()) {
            suscripciones.guardar(nueva);
            auditoria.registrarCambio("SUSCRIPCION_VENCIDA", "suscripcion", id, actual, nueva);
            avisarCambio(clinica, actual, nueva);
            return;
        }
        Integer aviso = enRevision.isPresent() ? null : actual.avisoPendiente(ahora, clinica.zona());
        if (aviso != null) {
            suscripciones.guardar(actual.avisada(aviso));
            avisarVencimiento(clinica, actual);
        }
    }

    private void alertarSiTarda(Clinica clinica, Pago pago, Instant ahora) {
        if (pago.alertadoEn() == null && !pago.creadoEn().plus(ALERTA_DE_PAGO).isAfter(ahora)) {
            suscripciones.marcarAlertado(clinica.id(), pago.id(), ahora);
            enviar(correoAlertas, "Pago sin revisar hace 24 horas: " + clinica.nombre(),
                    "Revisa el comprobante. Si su plan vence, la baja a Gratis espera como máximo 72 horas.");
        }
    }

    private void avisarVencimiento(Clinica clinica, Suscripcion s) {
        String fecha = fecha(s.fin(), clinica.zona());
        String que = s.estado() == Suscripcion.Estado.EN_PRUEBA ? "Tu prueba gratuita termina" : "Tu plan vence";
        enviar(clinica.email(), que + " el " + fecha, """
                %s el %s.
                Para seguir sin cambios, registra tu pago aquí:
                %s/panel/configuracion/plan
                """.formatted(que, fecha, appUrl));
    }

    private void avisarCambio(Clinica clinica, Suscripcion antes, Suscripcion ahora) {
        if (ahora.estado() == Suscripcion.Estado.EN_GRACIA) {
            enviar(clinica.email(), "Tu plan venció: tienes 7 días para renovarlo", """
                    Tu plan venció, pero todo sigue funcionando hasta el %s.
                    Si no lo renuevas, pasarás al plan Gratis. No se borra ningún dato.
                    %s/panel/configuracion/plan
                    """.formatted(fecha(ahora.graciaHasta(), clinica.zona()), appUrl));
        } else {
            enviar(clinica.email(), "Ahora tienes el plan Gratis", """
                    %s y tu clínica pasó al plan Gratis.
                    Tus datos y tus citas siguen ahí. Puedes contratar un plan cuando quieras:
                    %s/panel/configuracion/plan
                    """.formatted(antes.estado() == Suscripcion.Estado.EN_PRUEBA ? "Terminó tu prueba" : "Terminó el plazo para renovar", appUrl));
        }
    }

    private void enviar(String para, String asunto, String texto) {
        correos.enviar(new Correos.Correo(para, asunto, texto));
    }

    private static String fecha(Instant momento, ZoneId zona) {
        return FECHA.format(momento.atZone(zona));
    }
}
