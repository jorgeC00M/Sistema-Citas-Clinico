package bo.prollajta.citas.profesionales;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import bo.prollajta.citas.compartido.error.ErrorNegocio;
import bo.prollajta.citas.profesionales.dominio.Bloque;
import bo.prollajta.citas.profesionales.dominio.Departamento;
import bo.prollajta.citas.profesionales.dominio.Excepcion;
import bo.prollajta.citas.profesionales.dominio.Excepcion.Tipo;
import bo.prollajta.citas.profesionales.dominio.Feriado;
import bo.prollajta.citas.profesionales.dominio.Horario;
import bo.prollajta.citas.profesionales.dominio.HorarioEfectivo;
import bo.prollajta.citas.profesionales.dominio.Modalidad;
import bo.prollajta.citas.profesionales.dominio.Sede;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Horario semanal − bloqueos − feriados + horas extra (04 §6). El 08/03/2027 es lunes. */
class HorarioEfectivoTest {

    private static final ZoneId LA_PAZ = ZoneId.of("America/La_Paz");
    private static final LocalDate LUNES = LocalDate.of(2027, 3, 8);
    private static final Sede CENTRO = sede(Departamento.COCHABAMBA);
    private static final Sede NORTE = sede(Departamento.LA_PAZ);
    private static final Horario NORMAL = new Horario(LocalDate.of(2027, 1, 1),
            List.of(bloque(CENTRO, 1, "09:00", "13:00"), bloque(CENTRO, 1, "15:00", "19:00"), bloque(NORTE, 2, "09:00", "12:00")));

    @Test
    void sinCambiosEsElHorarioSemanal() {
        assertThat(tramos(LUNES, List.of(), List.of())).isEqualTo("09:00-13:00 15:00-19:00");
        assertThat(tramos(LUNES.plusDays(2), List.of(), List.of())).isEmpty();
        assertThat(tramos(LocalDate.of(2026, 12, 28), List.of(), List.of())).as("antes de empezar").isEmpty();
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "2027-03-08T10:00|2027-03-08T11:00|09:00-10:00 11:00-13:00 15:00-19:00",
        "2027-03-08T12:00|2027-03-08T16:00|09:00-12:00 16:00-19:00",
        "2027-03-08T09:00|2027-03-08T13:00|15:00-19:00",
        "2027-03-08T13:00|2027-03-08T15:00|09:00-13:00 15:00-19:00",
        "2027-03-08T00:00|2027-03-09T00:00|''",
        "2027-03-01T00:00|2027-03-20T00:00|''",
        "2027-03-06T00:00|2027-03-08T10:00|10:00-13:00 15:00-19:00",
        "2027-03-08T18:00|2027-03-12T00:00|09:00-13:00 15:00-18:00",
        "2027-03-09T00:00|2027-03-10T00:00|09:00-13:00 15:00-19:00"})
    void unBloqueoQuitaSoloSuParte(LocalDateTime inicio, LocalDateTime fin, String quedan) {
        assertThat(tramos(LUNES, List.of(excepcion(null, Tipo.BLOQUEO, inicio, fin)), List.of())).isEqualTo(quedan);
    }

    @Test
    void cerrarUnaSedeNoAfectaALaOtra() {
        var cierre = excepcion(NORTE, Tipo.BLOQUEO, LUNES.atStartOfDay(), LUNES.plusDays(7).atStartOfDay());
        assertThat(tramos(LUNES, List.of(cierre), List.of())).isEqualTo("09:00-13:00 15:00-19:00");
        assertThat(tramos(LUNES.plusDays(1), List.of(cierre), List.of())).isEmpty();
    }

    @Test
    void elHorarioExtraSeSumaSinContarDosVecesLoQueYaAtendia() {
        var extra = excepcion(CENTRO, Tipo.HORARIO_EXTRA, LUNES.atTime(12, 0), LUNES.atTime(16, 0));
        assertThat(tramos(LUNES, List.of(extra), List.of())).isEqualTo("09:00-13:00 13:00-15:00 15:00-19:00");
        var sabado = excepcion(CENTRO, Tipo.HORARIO_EXTRA, LUNES.plusDays(5).atTime(9, 0), LUNES.plusDays(5).atTime(12, 0));
        assertThat(tramos(LUNES.plusDays(5), List.of(sabado), List.of())).isEqualTo("09:00-12:00");
        var cierre = excepcion(null, Tipo.BLOQUEO, LUNES.plusDays(5).atTime(11, 0), LUNES.plusDays(6).atStartOfDay());
        assertThat(tramos(LUNES.plusDays(5), List.of(sabado, cierre), List.of())).as("el bloqueo gana").isEqualTo("09:00-11:00");
    }

    @Test
    void unFeriadoCierraSalvoQueLaClinicaAtienda() {
        assertThat(tramos(LUNES, List.of(), List.of(feriado(LUNES, null, false)))).isEmpty();
        assertThat(tramos(LUNES, List.of(), List.of(feriado(LUNES, null, true)))).isEqualTo("09:00-13:00 15:00-19:00");
        assertThat(tramos(LUNES, List.of(), List.of(feriado(LUNES, Departamento.LA_PAZ, false)))).as("de otro departamento").isNotEmpty();
        assertThat(tramos(LUNES.plusDays(1), List.of(), List.of(feriado(LUNES.plusDays(1), Departamento.LA_PAZ, false)))).isEmpty();
    }

    @Test
    void elHorarioNuevoEmpiezaEnSuFecha() {
        var nuevo = new Horario(LUNES.plusDays(7), List.of(bloque(CENTRO, 1, "08:00", "10:00")));
        var calculo = new HorarioEfectivo(List.of(NORMAL, nuevo), List.of(), List.of(), sedes());
        assertThat(texto(calculo, LUNES)).isEqualTo("09:00-13:00 15:00-19:00");
        assertThat(texto(calculo, LUNES.plusDays(7))).isEqualTo("08:00-10:00");
    }

    @Test
    void unProfesionalNoPuedeEstarEnDosLugares() {
        assertThatCode(() -> NORMAL.validar(30)).doesNotThrowAnyException();
        assertThatCode(() -> dos(bloque(CENTRO, 1, "09:00", "12:00"), bloque(CENTRO, 1, "12:00", "14:00"))).doesNotThrowAnyException();
        assertThatCode(() -> dos(bloque(CENTRO, 1, "09:00", "12:00"), bloque(NORTE, 1, "12:30", "14:00"))).doesNotThrowAnyException();
        assertThatThrownBy(() -> dos(bloque(CENTRO, 1, "09:00", "12:00"), bloque(CENTRO, 1, "11:59", "14:00"))).isInstanceOf(ErrorNegocio.class);
        assertThatThrownBy(() -> dos(bloque(CENTRO, 1, "09:00", "12:00"), bloque(NORTE, 1, "12:29", "14:00"))).isInstanceOf(ErrorNegocio.class);
        assertThatThrownBy(() -> dos(bloque(NORTE, 1, "12:29", "14:00"), bloque(CENTRO, 1, "09:00", "12:00"))).isInstanceOf(ErrorNegocio.class);
        assertThatThrownBy(() -> dos(bloque(CENTRO, 1, "09:00", "12:00"), bloque(CENTRO, 2, "12:00", "12:00"))).isInstanceOf(ErrorNegocio.class);
    }

    private static void dos(Bloque a, Bloque b) {
        new Horario(LUNES, List.of(a, b)).validar(30);
    }

    private static String tramos(LocalDate fecha, List<Excepcion> excepciones, List<Feriado> feriados) {
        return texto(new HorarioEfectivo(List.of(NORMAL), excepciones, feriados, sedes()), fecha);
    }

    private static String texto(HorarioEfectivo calculo, LocalDate fecha) {
        return String.join(" ", calculo.en(fecha).tramos().stream().map(t -> t.inicio() + "-" + t.fin()).toList());
    }

    private static Map<UUID, Sede> sedes() {
        return Map.of(CENTRO.id(), CENTRO, NORTE.id(), NORTE);
    }

    private static Sede sede(Departamento departamento) {
        return new Sede(UUID.randomUUID(), "Sede", null, null, "X", departamento, null, null, null, null, LA_PAZ.getId(), null, true, 1);
    }

    private static Bloque bloque(Sede sede, int dia, String inicio, String fin) {
        return new Bloque(sede.id(), dia, LocalTime.parse(inicio), LocalTime.parse(fin), Modalidad.AMBAS, List.of());
    }

    private static Excepcion excepcion(Sede sede, Tipo tipo, LocalDateTime inicio, LocalDateTime fin) {
        return new Excepcion(UUID.randomUUID(), UUID.randomUUID(), sede == null ? null : sede.id(), tipo, inicio.atZone(LA_PAZ).toInstant(),
                fin.atZone(LA_PAZ).toInstant(), null);
    }

    private static Feriado feriado(LocalDate fecha, Departamento departamento, boolean atiende) {
        return new Feriado(1, fecha, "Feriado", departamento, atiende);
    }
}
