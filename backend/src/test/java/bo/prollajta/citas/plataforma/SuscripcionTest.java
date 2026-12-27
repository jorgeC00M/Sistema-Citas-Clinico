package bo.prollajta.citas.plataforma;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import bo.prollajta.citas.compartido.error.ErrorNegocio;
import bo.prollajta.citas.plataforma.Organizaciones.Tipo;
import bo.prollajta.citas.plataforma.dominio.Periodo;
import bo.prollajta.citas.plataforma.dominio.Suscripcion;
import bo.prollajta.citas.plataforma.dominio.Suscripcion.Estado;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Tabla de estados de 02_PLATAFORMA §2, sin base de datos. */
class SuscripcionTest {

    private static final ZoneId BOLIVIA = ZoneId.of("America/La_Paz");
    private static final Instant HOY = Instant.parse("2027-03-08T12:00:00Z");

    private static Instant en(int dias) {
        return HOY.plus(Duration.ofDays(dias));
    }

    private static Suscripcion prueba() {
        return Suscripcion.prueba(UUID.randomUUID(), Tipo.CONSULTORIO, HOY);
    }

    private static Suscripcion vigente() {
        return prueba().pagar("CLINICA", Periodo.MENSUAL, HOY, BOLIVIA);
    }

    @Test
    void laPruebaDura30DiasYPasaAGratis() {
        assertThat(prueba().plan()).isEqualTo("PROFESIONAL");
        assertThat(prueba().alDia(en(29), false).estado()).isEqualTo(Estado.EN_PRUEBA);
        var vencida = prueba().alDia(en(30), false);
        assertThat(vencida.estado()).isEqualTo(Estado.GRATIS);
        assertThat(vencida.plan()).isEqualTo("GRATIS");
        assertThat(vencida.fin()).isNull();
    }

    @Test
    void pagarDuranteLaPruebaNoPierdeLosDiasQueFaltan() {
        assertThat(vigente().fin()).isEqualTo(Instant.parse("2027-05-07T12:00:00Z"));
    }

    @Test
    void venceEntraEnGraciaYLuegoBajaAGratis() {
        var s = vigente();
        var gracia = s.alDia(s.fin(), false);
        assertThat(gracia.estado()).isEqualTo(Estado.EN_GRACIA);
        assertThat(gracia.plan()).isEqualTo("CLINICA");
        assertThat(gracia.graciaHasta()).isEqualTo(s.fin().plus(Duration.ofDays(7)));
        assertThat(gracia.alDia(gracia.graciaHasta().minusSeconds(1), false)).isEqualTo(gracia);
        assertThat(gracia.alDia(gracia.graciaHasta(), false).estado()).isEqualTo(Estado.GRATIS);
    }

    /** CP-PLA-01. */
    @Test
    void unPagoEnRevisionPausaLaBajaComoMaximo72Horas() {
        var s = vigente();
        var gracia = s.alDia(s.fin(), true);
        assertThat(gracia.alDia(gracia.graciaHasta().plus(Duration.ofHours(71)), true).estado()).isEqualTo(Estado.EN_GRACIA);
        assertThat(gracia.alDia(gracia.graciaHasta().plus(Duration.ofHours(72)), true).estado()).isEqualTo(Estado.GRATIS);
    }

    @Test
    void siLaTareaEstuvoDiasSinCorrerDaTodosLosPasos() {
        assertThat(vigente().alDia(en(200), false).estado()).isEqualTo(Estado.GRATIS);
    }

    @Test
    void renovarTardeNoRegalaLaGraciaPeroOtroPlanEmpiezaHoy() {
        var s = vigente();
        var gracia = s.alDia(s.fin(), false);
        Instant tarde = s.fin().plus(Duration.ofDays(3));
        assertThat(gracia.pagar("CLINICA", Periodo.MENSUAL, tarde, BOLIVIA).fin()).isEqualTo(Instant.parse("2027-06-07T12:00:00Z"));
        assertThat(gracia.pagar("PROFESIONAL", Periodo.MENSUAL, tarde, BOLIVIA).fin()).isEqualTo(Instant.parse("2027-06-10T12:00:00Z"));
    }

    @Test
    void avisaUnaVezA7_3_1Y0Dias() {
        var s = prueba();
        assertThat(s.avisoPendiente(en(22), BOLIVIA)).isNull();
        assertThat(s.avisoPendiente(en(23), BOLIVIA)).isEqualTo(7);
        assertThat(s.avisada(7).avisoPendiente(en(24), BOLIVIA)).isNull();
        assertThat(s.avisada(7).avisoPendiente(en(27), BOLIVIA)).isEqualTo(3);
        assertThat(s.avisada(7).avisoPendiente(en(29), BOLIVIA)).as("si se saltó uno, envía solo el que toca").isEqualTo(1);
        assertThat(s.avisada(1).avisoPendiente(en(30).minusSeconds(60), BOLIVIA)).isZero();
        assertThat(s.avisada(0).avisoPendiente(en(30).minusSeconds(60), BOLIVIA)).isNull();
    }

    @Test
    void soloSeExtiendeUnaPruebaEnCurso() {
        assertThat(prueba().extenderPrueba(15, HOY).fin()).isEqualTo(en(45));
        assertThatThrownBy(() -> vigente().extenderPrueba(15, HOY)).isInstanceOf(ErrorNegocio.class);
        assertThatThrownBy(() -> prueba().alDia(en(31), false).cambiarPlan("CLINICA", HOY)).isInstanceOf(ErrorNegocio.class);
    }
}
