package bo.prollajta.citas.plataforma.aplicacion;

import bo.prollajta.citas.auditoria.Auditoria;
import bo.prollajta.citas.compartido.archivo.Archivos;
import bo.prollajta.citas.compartido.archivo.Archivos.Archivo;
import bo.prollajta.citas.compartido.contexto.Contexto;
import bo.prollajta.citas.compartido.contexto.ContextoOrganizacion;
import bo.prollajta.citas.compartido.contexto.Transacciones;
import bo.prollajta.citas.compartido.error.ErrorNegocio;
import bo.prollajta.citas.mensajeria.Correos;
import bo.prollajta.citas.plataforma.datos.CatalogoRepositorio;
import bo.prollajta.citas.plataforma.dominio.Fila;
import bo.prollajta.citas.plataforma.dominio.Filtro;
import bo.prollajta.citas.plataforma.datos.ClinicaRepositorio;
import bo.prollajta.citas.plataforma.datos.SuscripcionRepositorio;
import bo.prollajta.citas.plataforma.dominio.Uso;
import bo.prollajta.citas.plataforma.dominio.Clinica;
import bo.prollajta.citas.plataforma.dominio.Pago;
import bo.prollajta.citas.plataforma.dominio.Suscripcion;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;
import org.springframework.stereotype.Service;

/**
 * Lo que hace el superadministrador (PLT-11, PLT-12). Trabaja en una clínica a la vez, con el contexto de esa clínica:
 * todo queda en su auditoría, a la vista de su dueño.
 */
@Service
public class AdministrarClinicas {

    private final Transacciones transacciones;
    private final CatalogoRepositorio catalogo;
    private final ClinicaRepositorio clinicas;
    private final SuscripcionRepositorio suscripciones;
    private final Archivos archivos;
    private final Auditoria auditoria;
    private final Correos correos;
    private final Clock reloj;

    AdministrarClinicas(Transacciones transacciones, CatalogoRepositorio catalogo, ClinicaRepositorio clinicas,
            SuscripcionRepositorio suscripciones, Archivos archivos, Auditoria auditoria, Correos correos, Clock reloj) {
        this.transacciones = transacciones;
        this.catalogo = catalogo;
        this.clinicas = clinicas;
        this.suscripciones = suscripciones;
        this.archivos = archivos;
        this.auditoria = auditoria;
        this.correos = correos;
        this.reloj = reloj;
    }

    public List<Fila> listar(Filtro filtro, int limite) {
        return catalogo.clinicas(filtro, limite);
    }

    public Detalle ver(UUID clinicaId) {
        return en(clinicaId, () -> {
            var clinica = clinicas.leer(clinicaId);
            var mes = reloj.instant().atZone(clinica.zona()).toLocalDate().withDayOfMonth(1);
            return new Detalle(clinica, suscripciones.leer(clinicaId), suscripciones.uso(clinicaId, mes), suscripciones.pagos(clinicaId));
        });
    }

    public record Detalle(Clinica clinica, Suscripcion suscripcion, Uso uso, List<Pago> pagos) {}

    public Archivo comprobante(UUID clinicaId, UUID pagoId) {
        return en(clinicaId, () -> archivos.leer(suscripciones.pago(clinicaId, pagoId).comprobanteId(), Archivos.Uso.COMPROBANTE)
                .orElseThrow(ErrorNegocio::noEncontrado));
    }

    public void confirmarPago(UUID clinicaId, UUID pagoId) {
        en(clinicaId, () -> {
            var actual = suscripciones.bloquear(clinicaId);
            var pago = pendiente(clinicaId, pagoId);
            var clinica = clinicas.leer(clinicaId);
            var ahora = reloj.instant();
            var nueva = actual.pagar(pago.plan(), pago.periodo(), ahora, clinica.zona());
            suscripciones.guardar(nueva);
            suscripciones.resolverPago(clinicaId, pagoId, Pago.Estado.CONFIRMADO, null, yo(), ahora);
            auditoria.registrar("PAGO_PLAN_CONFIRMADO", "pago_suscripcion", pagoId, Map.of("montoCentavos", pago.montoCentavos()));
            auditoria.registrarCambio("SUSCRIPCION_RENOVADA", "suscripcion", clinicaId, actual, nueva);
            avisar(clinica, "Confirmamos tu pago", "Recibimos tu pago. Tu plan ya está al día. ¡Gracias!");
            return null;
        });
    }

    public void rechazarPago(UUID clinicaId, UUID pagoId, String motivo) {
        en(clinicaId, () -> {
            suscripciones.bloquear(clinicaId);
            pendiente(clinicaId, pagoId);
            suscripciones.resolverPago(clinicaId, pagoId, Pago.Estado.RECHAZADO, motivo, yo(), reloj.instant());
            auditoria.registrar("PAGO_PLAN_RECHAZADO", "pago_suscripcion", pagoId, Map.of("motivo", motivo));
            avisar(clinicas.leer(clinicaId), "No pudimos confirmar tu pago", """
                    Revisamos tu comprobante y no pudimos confirmarlo.
                    Motivo: %s
                    Puedes registrar el pago otra vez desde Configuración → Plan.
                    """.formatted(motivo));
            return null;
        });
    }

    public void extenderPrueba(UUID clinicaId, int dias) {
        cambiarSuscripcion(clinicaId, "PRUEBA_EXTENDIDA", s -> s.extenderPrueba(dias, reloj.instant()));
    }

    public void cambiarPlan(UUID clinicaId, String plan) {
        cambiarSuscripcion(clinicaId, "PLAN_CAMBIADO", s -> s.cambiarPlan(suscripciones.plan(plan).codigo(), reloj.instant()));
    }

    /** No toca la suscripción: al reactivarla sigue como estaba (D-42). */
    public void suspender(UUID clinicaId, String motivo) {
        cambiarEstado(clinicaId, Clinica.Estado.ACTIVA, Clinica.Estado.SUSPENDIDA, motivo);
    }

    public void reactivar(UUID clinicaId) {
        cambiarEstado(clinicaId, Clinica.Estado.SUSPENDIDA, Clinica.Estado.ACTIVA, null);
    }

    private void cambiarEstado(UUID clinicaId, Clinica.Estado desde, Clinica.Estado hacia, String motivo) {
        en(clinicaId, () -> {
            var clinica = clinicas.bloquear(clinicaId);
            if (clinica.estado() != desde) {
                throw ErrorNegocio.conflicto("ESTADO_INVALIDO", "La clínica ya cambió de estado. Vuelve a cargar la página.");
            }
            clinicas.cambiarEstado(clinicaId, hacia, motivo);
            boolean suspendida = hacia == Clinica.Estado.SUSPENDIDA;
            auditoria.registrar(suspendida ? "CLINICA_SUSPENDIDA" : "CLINICA_REACTIVADA", "organizacion", clinicaId,
                    suspendida ? Map.of("motivo", motivo) : Map.of());
            avisar(clinica, suspendida ? "Suspendimos tu cuenta" : "Tu cuenta está activa otra vez", suspendida ? """
                    Tu clínica no puede recibir reservas nuevas ni agregar personas por ahora.
                    Tu agenda, las citas ya dadas y las fichas siguen disponibles.
                    Motivo: %s
                    """.formatted(motivo) : "Tu clínica vuelve a funcionar con normalidad.");
            return null;
        });
    }

    private void cambiarSuscripcion(UUID clinicaId, String accion, UnaryOperator<Suscripcion> cambio) {
        en(clinicaId, () -> {
            var actual = suscripciones.bloquear(clinicaId);
            var nueva = cambio.apply(actual);
            suscripciones.guardar(nueva);
            auditoria.registrarCambio(accion, "suscripcion", clinicaId, actual, nueva);
            return null;
        });
    }

    private Pago pendiente(UUID clinicaId, UUID pagoId) {
        var pago = suscripciones.pago(clinicaId, pagoId);
        if (pago.estado() != Pago.Estado.PENDIENTE) {
            throw ErrorNegocio.conflicto("PAGO_RESUELTO", "Este pago ya fue revisado.");
        }
        return pago;
    }

    private void avisar(Clinica clinica, String asunto, String texto) {
        correos.enviar(new Correos.Correo(clinica.email(), asunto, texto));
    }

    private <T> T en(UUID clinicaId, Supplier<T> operacion) {
        return transacciones.en(Contexto.de(clinicaId, yo()), operacion);
    }

    private static UUID yo() {
        return ContextoOrganizacion.actual().usuarioId();
    }
}
