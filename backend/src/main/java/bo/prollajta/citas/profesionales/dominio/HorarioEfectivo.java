package bo.prollajta.citas.profesionales.dominio;

import bo.prollajta.citas.profesionales.dominio.Excepcion.Tipo;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Cuándo atiende de verdad un profesional: horario semanal + horarios extra − bloqueos − feriados (04 §6). No depende de
 * la base ni del reloj, para poder probarlo a fondo.
 *
 * @param horarios ordenados por fecha
 * @param sedes solo las activas
 */
public record HorarioEfectivo(List<Horario> horarios, List<Excepcion> excepciones, List<Feriado> feriados, Map<UUID, Sede> sedes) {

    /** @param feriado su nombre, aunque ese día se atienda; nulo si no es feriado */
    public record Dia(LocalDate fecha, String feriado, List<Tramo> tramos) {}

    public record Tramo(LocalTime inicio, LocalTime fin, UUID sedeId, Modalidad modalidad, List<UUID> servicios) {}

    public Dia en(LocalDate fecha) {
        var delDia = feriados.stream().filter(f -> f.fecha().equals(fecha)).toList();
        var tramos = tramosDe(fecha).stream()
                .filter(t -> delDia.stream().noneMatch(f -> !f.atiende() && f.aplicaEn(sedes.get(t.sedeId()))))
                .flatMap(t -> quitarBloqueos(fecha, t).stream())
                .sorted(Comparator.comparing(Tramo::inicio)).toList();
        String feriado = delDia.stream().filter(f -> sedes.values().stream().anyMatch(f::aplicaEn)).map(Feriado::nombre)
                .findFirst().orElse(null);
        return new Dia(fecha, feriado, tramos);
    }

    private List<Tramo> tramosDe(LocalDate fecha) {
        int dia = fecha.getDayOfWeek().getValue();
        var semanales = horarios.stream().filter(h -> !h.desde().isAfter(fecha)).reduce((a, b) -> b).stream()
                .flatMap(h -> h.bloques().stream()).filter(b -> b.dia() == dia && sedes.containsKey(b.sedeId()))
                .map(HorarioEfectivo::tramo).toList();
        var todos = new ArrayList<>(semanales);
        for (var e : excepciones) {
            if (e.tipo() == Tipo.HORARIO_EXTRA && sedes.containsKey(e.sedeId())) {
                var zona = sedes.get(e.sedeId()).zona();
                if (e.inicioEn(zona).toLocalDate().equals(fecha)) {
                    // Lo que ya cubre el horario semanal no se cuenta dos veces.
                    List<Tramo> extra = List.of(tramo(e.comoBloque(zona)));
                    for (var s : semanales) {
                        extra = extra.stream().flatMap(t -> quitar(t, s.inicio(), s.fin()).stream()).toList();
                    }
                    todos.addAll(extra);
                }
            }
        }
        return todos;
    }

    private static Tramo tramo(Bloque b) {
        return new Tramo(b.inicio(), b.fin(), b.sedeId(), b.modalidad(), b.servicios());
    }

    private List<Tramo> quitarBloqueos(LocalDate fecha, Tramo tramo) {
        var zona = sedes.get(tramo.sedeId()).zona();
        LocalDateTime amanece = fecha.atStartOfDay();
        LocalDateTime anochece = amanece.plusDays(1);
        List<Tramo> quedan = List.of(tramo);
        for (var e : excepciones) {
            var desde = e.inicioEn(zona);
            var hasta = e.finEn(zona);
            if (e.tipo() == Tipo.BLOQUEO && (e.sedeId() == null || e.sedeId().equals(tramo.sedeId()))
                    && desde.isBefore(anochece) && hasta.isAfter(amanece)) {
                var inicio = desde.isBefore(amanece) ? LocalTime.MIN : desde.toLocalTime();
                var fin = hasta.isBefore(anochece) ? hasta.toLocalTime() : LocalTime.MAX;
                quedan = quedan.stream().flatMap(t -> quitar(t, inicio, fin).stream()).toList();
            }
        }
        return quedan;
    }

    /** Lo que queda del tramo antes y después de lo ocupado. */
    private static List<Tramo> quitar(Tramo t, LocalTime inicio, LocalTime fin) {
        if (!inicio.isBefore(t.fin()) || !fin.isAfter(t.inicio())) {
            return List.of(t);
        }
        var quedan = new ArrayList<Tramo>();
        if (t.inicio().isBefore(inicio)) {
            quedan.add(new Tramo(t.inicio(), inicio, t.sedeId(), t.modalidad(), t.servicios()));
        }
        if (fin.isBefore(t.fin())) {
            quedan.add(new Tramo(fin, t.fin(), t.sedeId(), t.modalidad(), t.servicios()));
        }
        return quedan;
    }
}
