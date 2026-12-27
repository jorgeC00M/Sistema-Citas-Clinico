package bo.prollajta.citas.plataforma.aplicacion;

import bo.prollajta.citas.auditoria.Auditoria;
import bo.prollajta.citas.compartido.Ids;
import bo.prollajta.citas.compartido.archivo.Archivos;
import bo.prollajta.citas.compartido.contexto.ContextoOrganizacion;
import bo.prollajta.citas.compartido.error.ErrorNegocio;
import bo.prollajta.citas.mensajeria.Correos;
import bo.prollajta.citas.plataforma.datos.ClinicaRepositorio;
import bo.prollajta.citas.plataforma.datos.SuscripcionRepositorio;
import bo.prollajta.citas.plataforma.dominio.Uso;
import bo.prollajta.citas.plataforma.dominio.Pago;
import bo.prollajta.citas.plataforma.dominio.Periodo;
import bo.prollajta.citas.plataforma.dominio.Plan;
import bo.prollajta.citas.plataforma.dominio.Suscripcion;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** El plan de la clínica activa: qué tiene, cuánto usa y cómo lo paga (PLT-05, PLT-06). */
@Service
@Transactional
public class MiPlan {

    private final ClinicaRepositorio clinicas;
    private final SuscripcionRepositorio suscripciones;
    private final Archivos archivos;
    private final Auditoria auditoria;
    private final Correos correos;
    private final Clock reloj;
    private final String correoAlertas;
    private final String instrucciones;

    MiPlan(ClinicaRepositorio clinicas, SuscripcionRepositorio suscripciones, Archivos archivos, Auditoria auditoria,
            Correos correos, Clock reloj, @Value("${app.correo-alertas}") String correoAlertas,
            @Value("${app.instrucciones-pago}") String instrucciones) {
        this.clinicas = clinicas;
        this.suscripciones = suscripciones;
        this.archivos = archivos;
        this.auditoria = auditoria;
        this.correos = correos;
        this.reloj = reloj;
        this.correoAlertas = correoAlertas;
        this.instrucciones = instrucciones;
    }

    public Vista ver() {
        UUID id = ContextoOrganizacion.organizacionObligatoria();
        var mes = reloj.instant().atZone(clinicas.leer(id).zona()).toLocalDate().withDayOfMonth(1);
        return new Vista(suscripciones.leer(id), suscripciones.planes(), suscripciones.uso(id, mes), suscripciones.pagos(id), instrucciones);
    }

    public record Vista(Suscripcion suscripcion, List<Plan> planes, Uso uso, List<Pago> pagos, String instrucciones) {}

    /** El monto lo pone el sistema. Queda en revisión hasta que el superadministrador vea el comprobante. */
    public UUID registrarPago(String codigoPlan, Periodo periodo, Pago.Metodo metodo, String referencia, byte[] comprobante) {
        UUID id = ContextoOrganizacion.organizacionObligatoria();
        var suscripcion = suscripciones.bloquear(id);
        if (suscripcion.estado() == Suscripcion.Estado.CANCELADA) {
            throw ErrorNegocio.conflicto("ESTADO_INVALIDO", "La cuenta está cancelada.");
        }
        if (suscripciones.enRevision(id).isPresent()) {
            throw ErrorNegocio.conflicto("PAGO_EN_REVISION", "Ya tienes un pago en revisión. Te avisaremos al confirmarlo.");
        }
        if (suscripcion.estado() == Suscripcion.Estado.VIGENTE && !suscripcion.plan().equals(codigoPlan)) {
            throw ErrorNegocio.regla("OTRO_PLAN", "Para cambiar de plan antes del vencimiento, escríbenos.");
        }
        Integer monto = suscripciones.plan(codigoPlan).precio(periodo);
        if (monto == null || monto == 0) {
            throw ErrorNegocio.campo("plan", "Ese plan no se paga por ese periodo.");
        }
        var pago = new Pago(Ids.nuevo(), codigoPlan, periodo, monto, metodo, referencia,
                archivos.guardar(Archivos.Uso.COMPROBANTE, comprobante), Pago.Estado.PENDIENTE, null, null, reloj.instant());
        suscripciones.crearPago(id, pago);
        auditoria.registrar("PAGO_PLAN_REGISTRADO", "pago_suscripcion", pago.id(),
                Map.of("plan", codigoPlan, "periodo", periodo.name(), "montoCentavos", monto));
        correos.enviar(new Correos.Correo(correoAlertas, "Pago por revisar: " + clinicas.leer(id).nombre(), """
                Una clínica registró un pago de su plan.
                Revisa el comprobante en Administración → %s.
                """.formatted(clinicas.leer(id).nombre())));
        return pago.id();
    }
}
