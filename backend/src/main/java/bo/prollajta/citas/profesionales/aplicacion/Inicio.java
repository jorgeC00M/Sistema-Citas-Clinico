package bo.prollajta.citas.profesionales.aplicacion;

import bo.prollajta.citas.profesionales.datos.HorarioRepositorio;
import bo.prollajta.citas.profesionales.datos.ProfesionalRepositorio;
import bo.prollajta.citas.profesionales.datos.SedeRepositorio;
import bo.prollajta.citas.profesionales.datos.ServicioRepositorio;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Qué pasos del asistente inicial ya están hechos (PLT-03). Sale de los datos: no hay nada que marcar. */
@Service
@Transactional(readOnly = true)
public class Inicio {

    private final SedeRepositorio sedes;
    private final ProfesionalRepositorio profesionales;
    private final ServicioRepositorio servicios;
    private final HorarioRepositorio horarios;

    Inicio(SedeRepositorio sedes, ProfesionalRepositorio profesionales, ServicioRepositorio servicios, HorarioRepositorio horarios) {
        this.sedes = sedes;
        this.profesionales = profesionales;
        this.servicios = servicios;
        this.horarios = horarios;
    }

    public record Pasos(boolean sede, boolean profesional, boolean servicios, boolean horario) {}

    public Pasos pasos() {
        return new Pasos(sedes.todas().stream().anyMatch(s -> s.activa() && s.direccion() != null),
                profesionales.todos().stream().anyMatch(p -> p.activo() && !p.especialidades().isEmpty()),
                !servicios.prestaciones().isEmpty(), horarios.hayAlguno());
    }
}
