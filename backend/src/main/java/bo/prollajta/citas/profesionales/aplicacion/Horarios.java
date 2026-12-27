package bo.prollajta.citas.profesionales.aplicacion;

import bo.prollajta.citas.auditoria.Auditoria;
import bo.prollajta.citas.compartido.Ids;
import bo.prollajta.citas.compartido.error.ErrorNegocio;
import bo.prollajta.citas.plataforma.Organizaciones;
import bo.prollajta.citas.profesionales.datos.HorarioRepositorio;
import bo.prollajta.citas.profesionales.datos.ProfesionalRepositorio;
import bo.prollajta.citas.profesionales.datos.SedeRepositorio;
import bo.prollajta.citas.profesionales.dominio.Bloque;
import bo.prollajta.citas.profesionales.dominio.Excepcion;
import bo.prollajta.citas.profesionales.dominio.Excepcion.Tipo;
import bo.prollajta.citas.profesionales.dominio.Horario;
import bo.prollajta.citas.profesionales.dominio.HorarioEfectivo;
import bo.prollajta.citas.profesionales.dominio.HorarioEfectivo.Dia;
import bo.prollajta.citas.profesionales.dominio.Sede;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Cuándo atiende cada profesional (PRO-13 a PRO-19). */
@Service
@Transactional
public class Horarios {

    private static final Duration MAXIMO_BLOQUEO = Duration.ofDays(366);

    private final HorarioRepositorio horarios;
    private final ProfesionalRepositorio profesionales;
    private final SedeRepositorio sedes;
    private final MisServicios servicios;
    private final Organizaciones organizaciones;
    private final Calendario calendario;
    private final Auditoria auditoria;

    Horarios(HorarioRepositorio horarios, ProfesionalRepositorio profesionales, SedeRepositorio sedes, MisServicios servicios,
            Organizaciones organizaciones, Calendario calendario, Auditoria auditoria) {
        this.horarios = horarios;
        this.profesionales = profesionales;
        this.sedes = sedes;
        this.servicios = servicios;
        this.organizaciones = organizaciones;
        this.calendario = calendario;
        this.auditoria = auditoria;
    }

    // ---------------------------------------------------------- horario semanal

    /** @param horarios el vigente, si hay, y los que ya tienen fecha futura */
    public record Semanal(LocalDate hoy, int version, List<Horario> horarios) {}

    public Semanal semanal(UUID profesionalId) {
        var profesional = profesionales.leer(profesionalId);
        var hoy = calendario.hoy();
        return new Semanal(hoy, profesional.horarioVersion(), horarios.desde(profesionalId, hoy));
    }

    /** @param desde nulo = hoy */
    public Semanal guardar(UUID profesionalId, LocalDate desde, List<Bloque> bloques, int version) {
        if (profesionales.bloquear(profesionalId).horarioVersion() != version) {
            throw new OptimisticLockingFailureException("La versión cambió");
        }
        var hoy = calendario.hoy();
        var nuevo = new Horario(desde == null ? hoy : desde, bloques);
        if (nuevo.desde().isBefore(hoy)) {
            throw ErrorNegocio.campo("desde", "Elige hoy o una fecha futura.");
        }
        var activas = sedesActivas();
        if (!activas.keySet().containsAll(bloques.stream().map(Bloque::sedeId).toList())) {
            throw Horario.error("Elige una sede activa.");
        }
        servicios.exigirExistentes(bloques.stream().flatMap(b -> b.servicios().stream()).toList());
        int traslado = organizaciones.trasladoMinimoMin();
        nuevo.validar(traslado);
        horarios.guardar(profesionalId, nuevo);
        exigirExtrasPosibles(profesionalId, activas, traslado);
        profesionales.subirHorarioVersion(profesionalId);
        auditoria.registrar("HORARIO_CAMBIADO", "profesional", profesionalId, Map.of("desde", nuevo.desde().toString()));
        return semanal(profesionalId);
    }

    /** Descarta un cambio que todavía no empieza. */
    public void descartar(UUID profesionalId, LocalDate desde) {
        profesionales.bloquear(profesionalId);
        if (!desde.isAfter(calendario.hoy()) || !horarios.borrar(profesionalId, desde)) {
            throw ErrorNegocio.noEncontrado();
        }
        profesionales.subirHorarioVersion(profesionalId);
        auditoria.registrar("HORARIO_DESCARTADO", "profesional", profesionalId, Map.of("desde", desde.toString()));
    }

    private void exigirExtrasPosibles(UUID profesionalId, Map<UUID, Sede> activas, int traslado) {
        for (var e : excepciones(profesionalId)) {
            if (e.tipo() == Tipo.HORARIO_EXTRA && activas.containsKey(e.sedeId())) {
                var zona = activas.get(e.sedeId()).zona();
                var extra = e.comoBloque(zona);
                var fecha = e.inicioEn(zona).toLocalDate();
                semanalesDe(profesionalId, fecha).stream()
                        .filter(b -> !b.sedeId().equals(extra.sedeId()) && b.choca(extra, traslado)).findFirst().ifPresent(b -> {
                            throw Horario.error("El " + Horario.describir(b) + " no deja llegar al horario extra del " + fecha(fecha)
                                    + " en otra sede.");
                        });
            }
        }
    }

    // --------------------------------------------------- bloqueos y horas extra

    /** Las que no terminaron. Con {@code profesionalId} nulo, los cierres de toda la clínica o de una sede. */
    public List<Excepcion> excepciones(UUID profesionalId) {
        if (profesionalId != null) {
            profesionales.leer(profesionalId);
        }
        return horarios.excepciones(profesionalId, calendario.ahora(), null);
    }

    /**
     * @param profesionalId nulo = para todos
     * @param sedeId nulo = en todas las sedes
     * @param inicio hora local de la sede
     */
    public UUID agregar(UUID profesionalId, UUID sedeId, Tipo tipo, LocalDateTime inicio, LocalDateTime fin, String motivo) {
        if (profesionalId != null) {
            profesionales.bloquear(profesionalId);
        }
        var activas = sedesActivas();
        if (sedeId != null && !activas.containsKey(sedeId)) {
            throw ErrorNegocio.campo("sedeId", "Elige una sede activa.");
        }
        ZoneId zona = sedeId == null ? calendario.zona() : activas.get(sedeId).zona();
        var nueva = new Excepcion(Ids.nuevo(), profesionalId, sedeId, tipo, inicio.atZone(zona).toInstant(), fin.atZone(zona).toInstant(), motivo);
        if (!inicio.isBefore(fin)) {
            throw ErrorNegocio.campo("fin", "Debe ser después del inicio.");
        }
        if (!nueva.fin().isAfter(calendario.ahora())) {
            throw ErrorNegocio.campo("fin", "Esa fecha ya pasó.");
        }
        if (Duration.between(nueva.inicio(), nueva.fin()).compareTo(MAXIMO_BLOQUEO) > 0) {
            throw ErrorNegocio.campo("fin", "Usa un máximo de un año.");
        }
        if (tipo == Tipo.HORARIO_EXTRA) {
            validarExtra(nueva, activas, inicio, fin);
        }
        horarios.crear(nueva);
        // El motivo puede ser un dato de salud ("cirugía"): no se copia a la auditoría.
        auditoria.registrar(tipo == Tipo.BLOQUEO ? "BLOQUEO_CREADO" : "HORARIO_EXTRA_CREADO", "excepcion_horario", nueva.id(),
                Map.of("inicio", nueva.inicio().toString(), "fin", nueva.fin().toString()));
        return nueva.id();
    }

    private void validarExtra(Excepcion nueva, Map<UUID, Sede> activas, LocalDateTime inicio, LocalDateTime fin) {
        if (nueva.sedeId() == null) {
            throw ErrorNegocio.campo("sedeId", "Elige una sede.");
        }
        var dia = inicio.toLocalDate();
        if (!fin.toLocalDate().equals(dia)) {
            throw ErrorNegocio.campo("fin", "Debe terminar el mismo día.");
        }
        var sede = activas.get(nueva.sedeId());
        horarios.feriados(dia, dia).stream().filter(f -> !f.atiende() && f.aplicaEn(sede)).findFirst().ifPresent(f -> {
            throw ErrorNegocio.campo("inicio", "Ese día es feriado (" + f.nombre() + "). Primero marca que la clínica atiende.");
        });
        int traslado = organizaciones.trasladoMinimoMin();
        var bloque = nueva.comoBloque(sede.zona());
        semanalesDe(nueva.profesionalId(), dia).stream().filter(b -> b.choca(bloque, traslado)).findFirst().ifPresent(b -> {
            throw ErrorNegocio.campo("inicio", "Se cruza con su horario del " + Horario.describir(b) + ".");
        });
        for (var otra : horarios.excepciones(nueva.profesionalId(), nueva.inicio().minus(Duration.ofDays(1)), nueva.fin().plus(Duration.ofDays(1)))) {
            if (otra.tipo() == Tipo.HORARIO_EXTRA && activas.containsKey(otra.sedeId())
                    && otra.inicioEn(activas.get(otra.sedeId()).zona()).toLocalDate().equals(dia)
                    && otra.comoBloque(activas.get(otra.sedeId()).zona()).choca(bloque, traslado)) {
                throw ErrorNegocio.campo("inicio", "Se cruza con otro horario extra de ese día.");
            }
        }
    }

    public void quitar(UUID profesionalId, UUID id) {
        if (!horarios.borrarExcepcion(profesionalId, id, calendario.ahora())) {
            throw ErrorNegocio.noEncontrado();
        }
        auditoria.registrar("EXCEPCION_QUITADA", "excepcion_horario", id);
    }

    // --------------------------------------------------------- resultado final

    /** Siete días de atención real desde esa fecha (04 §6). Quien está inactivo no atiende. */
    public List<Dia> efectivo(UUID profesionalId, LocalDate desde) {
        boolean activo = profesionales.leer(profesionalId).activo();
        var hasta = desde.plusDays(6);
        var zona = calendario.zona();
        var calculo = new HorarioEfectivo(activo ? horarios.desde(profesionalId, desde) : List.of(),
                activo ? horarios.excepciones(profesionalId, desde.minusDays(1).atStartOfDay(zona).toInstant(),
                        hasta.plusDays(2).atStartOfDay(zona).toInstant()) : List.of(),
                horarios.feriados(desde, hasta), sedesActivas());
        return desde.datesUntil(hasta.plusDays(1)).map(calculo::en).toList();
    }

    private List<Bloque> semanalesDe(UUID profesionalId, LocalDate fecha) {
        return horarios.desde(profesionalId, fecha).stream().filter(h -> !h.desde().isAfter(fecha)).findFirst().stream()
                .flatMap(h -> h.bloques().stream()).filter(b -> b.dia() == fecha.getDayOfWeek().getValue()).toList();
    }

    private Map<UUID, Sede> sedesActivas() {
        return sedes.todas().stream().filter(Sede::activa).collect(Collectors.toMap(Sede::id, Function.identity()));
    }

    private static String fecha(LocalDate f) {
        return "%02d/%02d/%d".formatted(f.getDayOfMonth(), f.getMonthValue(), f.getYear());
    }
}
