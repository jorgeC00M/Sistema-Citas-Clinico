package bo.prollajta.citas.profesionales.aplicacion;

import bo.prollajta.citas.auditoria.Auditoria;
import bo.prollajta.citas.compartido.contexto.ContextoOrganizacion;
import bo.prollajta.citas.compartido.error.ErrorNegocio;
import bo.prollajta.citas.profesionales.datos.HorarioRepositorio;
import bo.prollajta.citas.profesionales.datos.SedeRepositorio;
import bo.prollajta.citas.profesionales.dominio.Feriado;
import bo.prollajta.citas.profesionales.dominio.Sede;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Feriados que afectan a la clínica activa (PRO-17). */
@Service
@Transactional
public class Feriados {

    private final HorarioRepositorio horarios;
    private final SedeRepositorio sedes;
    private final Auditoria auditoria;

    Feriados(HorarioRepositorio horarios, SedeRepositorio sedes, Auditoria auditoria) {
        this.horarios = horarios;
        this.sedes = sedes;
        this.auditoria = auditoria;
    }

    /** Los nacionales y los de los departamentos donde tiene sede. */
    public List<Feriado> del(int anio) {
        var activas = sedes.todas().stream().filter(Sede::activa).toList();
        return horarios.feriados(LocalDate.of(anio, 1, 1), LocalDate.of(anio, 12, 31)).stream()
                .filter(f -> activas.stream().anyMatch(f::aplicaEn)).toList();
    }

    public void atender(int feriadoId, boolean atiende) {
        if (!horarios.existeFeriado(feriadoId)) {
            throw ErrorNegocio.noEncontrado();
        }
        horarios.atender(feriadoId, atiende);
        auditoria.registrar("FERIADO_CAMBIADO", "organizacion", ContextoOrganizacion.organizacionObligatoria(),
                Map.of("feriado", feriadoId, "atiende", atiende));
    }
}
