package bo.prollajta.citas.plataforma.dominio;

import bo.prollajta.citas.compartido.error.ErrorNegocio;
import bo.prollajta.citas.plataforma.Organizaciones.Tipo;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

/**
 * Qué plan tiene una clínica y hasta cuándo (02 §2). Cada cambio devuelve una copia; las transiciones que no están en
 * la tabla de estados se rechazan.
 *
 * @param fin nulo solo en GRATIS y CANCELADA
 * @param ultimoAviso días del último aviso de vencimiento enviado, para no repetirlo
 */
public record Suscripcion(UUID organizacionId, String plan, Periodo periodo, Estado estado, Instant inicio, Instant fin,
        Instant graciaHasta, Integer ultimoAviso) {

    public enum Estado { EN_PRUEBA, VIGENTE, EN_GRACIA, GRATIS, CANCELADA }

    public static final String PLAN_GRATIS = "GRATIS";
    static final Duration PRUEBA = Duration.ofDays(30);
    static final Duration GRACIA = Duration.ofDays(7);
    /** Cuánto se espera de más si la clínica ya pagó y falta que revisemos su comprobante. */
    static final Duration PAUSA_POR_REVISION = Duration.ofHours(72);
    private static final List<Integer> AVISOS = List.of(0, 1, 3, 7);

    /** Una clínica prueba el plan que admite varios profesionales (D-50). */
    public static Suscripcion prueba(UUID organizacionId, Tipo tipo, Instant ahora) {
        return new Suscripcion(organizacionId, tipo == Tipo.CLINICA ? "CLINICA" : "PROFESIONAL", null, Estado.EN_PRUEBA, ahora, ahora.plus(PRUEBA), null, null);
    }

    /** Aplica lo que haya vencido. Si la tarea estuvo días sin correr, da todos los pasos pendientes. */
    public Suscripcion alDia(Instant ahora, boolean pagoEnRevision) {
        if (estado == Estado.VIGENTE && !fin.isAfter(ahora)) {
            return new Suscripcion(organizacionId, plan, periodo, Estado.EN_GRACIA, inicio, fin, fin.plus(GRACIA), 0)
                    .alDia(ahora, pagoEnRevision);
        }
        if (estado != Estado.EN_PRUEBA && estado != Estado.EN_GRACIA) {
            return this;
        }
        Instant limite = estado == Estado.EN_PRUEBA ? fin : graciaHasta;
        if (pagoEnRevision) {
            limite = limite.plus(PAUSA_POR_REVISION);
        }
        return limite.isAfter(ahora) ? this : aGratis(ahora);
    }

    /** Un pago confirmado. Nunca se pierden días ya pagados ni de prueba. */
    public Suscripcion pagar(String planPagado, Periodo pagado, Instant ahora, ZoneId zona) {
        Instant desde = switch (estado) {
            case VIGENTE -> fin;
            case EN_PRUEBA -> fin.isAfter(ahora) ? fin : ahora;
            // Renovar tarde no regala los días de gracia; contratar otro plan empieza de cero.
            case EN_GRACIA -> planPagado.equals(plan) ? fin : ahora;
            case GRATIS -> ahora;
            case CANCELADA -> throw noPermitido("La cuenta está cancelada.");
        };
        Instant hasta = desde.atZone(zona).plusMonths(pagado.meses()).toInstant();
        return new Suscripcion(organizacionId, planPagado, pagado, Estado.VIGENTE,
                estado == Estado.VIGENTE ? inicio : ahora, hasta, null, null);
    }

    public Suscripcion extenderPrueba(int dias, Instant ahora) {
        if (estado != Estado.EN_PRUEBA) {
            throw noPermitido("Solo se puede extender una prueba en curso.");
        }
        Instant desde = fin.isAfter(ahora) ? fin : ahora;
        return new Suscripcion(organizacionId, plan, periodo, estado, inicio, desde.plus(dias, ChronoUnit.DAYS), null, null);
    }

    public Suscripcion cambiarPlan(String nuevo, Instant ahora) {
        if (estado == Estado.GRATIS || estado == Estado.CANCELADA) {
            throw noPermitido("Esta clínica no tiene un plan pagado. Debe registrar un pago.");
        }
        return nuevo.equals(PLAN_GRATIS) ? aGratis(ahora)
                : new Suscripcion(organizacionId, nuevo, periodo, estado, inicio, fin, graciaHasta, ultimoAviso);
    }

    /** Si pronto pasará a Gratis: ya venció, o es la última semana de prueba. */
    public boolean porBajar(Instant ahora) {
        return estado == Estado.EN_GRACIA || estado == Estado.EN_PRUEBA && fin.isBefore(ahora.plus(Duration.ofDays(7)));
    }

    /** Aviso de vencimiento que toca enviar: 7, 3, 1 o 0 días. Nulo si no toca ninguno (PLT-07). */
    public Integer avisoPendiente(Instant ahora, ZoneId zona) {
        if (estado != Estado.EN_PRUEBA && estado != Estado.VIGENTE) {
            return null;
        }
        long dias = ChronoUnit.DAYS.between(ahora.atZone(zona).toLocalDate(), fin.atZone(zona).toLocalDate());
        if (dias < 0) {
            return null;
        }
        return AVISOS.stream().filter(a -> dias <= a).findFirst()
                .filter(a -> ultimoAviso == null || a < ultimoAviso).orElse(null);
    }

    public Suscripcion avisada(int dias) {
        return new Suscripcion(organizacionId, plan, periodo, estado, inicio, fin, graciaHasta, dias);
    }

    private Suscripcion aGratis(Instant ahora) {
        return new Suscripcion(organizacionId, PLAN_GRATIS, null, Estado.GRATIS, ahora, null, null, null);
    }

    private static ErrorNegocio noPermitido(String mensaje) {
        return ErrorNegocio.conflicto("ESTADO_INVALIDO", mensaje);
    }
}
