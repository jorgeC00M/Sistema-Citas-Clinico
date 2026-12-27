package bo.prollajta.citas.profesionales.aplicacion;

import bo.prollajta.citas.auditoria.Auditoria;
import bo.prollajta.citas.compartido.Ids;
import bo.prollajta.citas.compartido.Textos;
import bo.prollajta.citas.compartido.error.ErrorNegocio;
import bo.prollajta.citas.plataforma.Organizaciones;
import bo.prollajta.citas.profesionales.datos.ProfesionalRepositorio;
import bo.prollajta.citas.profesionales.datos.ServicioRepositorio;
import bo.prollajta.citas.profesionales.dominio.Servicio;
import bo.prollajta.citas.profesionales.dominio.Servicio.Plantilla;
import bo.prollajta.citas.profesionales.dominio.Servicio.Prestacion;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Qué ofrece la clínica activa y quién lo presta (PRO-07 a PRO-12). */
@Service
@Transactional
public class MisServicios {

    private final ServicioRepositorio servicios;
    private final ProfesionalRepositorio profesionales;
    private final Organizaciones organizaciones;
    private final Auditoria auditoria;

    MisServicios(ServicioRepositorio servicios, ProfesionalRepositorio profesionales, Organizaciones organizaciones, Auditoria auditoria) {
        this.servicios = servicios;
        this.profesionales = profesionales;
        this.organizaciones = organizaciones;
        this.auditoria = auditoria;
    }

    public record Lista(List<Servicio> servicios, List<Prestacion> prestaciones) {}

    public Lista listar() {
        return new Lista(servicios.todos(), servicios.prestaciones());
    }

    public List<Plantilla> plantillas() {
        return servicios.plantillas();
    }

    /** @param s su identificador, estado y versión no se usan */
    public UUID crear(Servicio s, Collection<UUID> loPrestan) {
        exigirEspecialidad(s);
        UUID id = Ids.nuevo();
        servicios.crear(con(s, id));
        asignar(id, loPrestan);
        auditoria.registrar("SERVICIO_CREADO", "servicio", id);
        return id;
    }

    /** Copia las sugeridas. Las que ya tiene, con el mismo nombre, no se repiten. */
    public void crearDesdePlantillas(Set<Integer> elegidas, Collection<UUID> loPrestan) {
        var nombres = servicios.todos().stream().filter(Servicio::activo).map(s -> Textos.sinAcentos(s.nombre())).collect(Collectors.toSet());
        for (var p : servicios.plantillas()) {
            if (elegidas.contains(p.id()) && nombres.add(Textos.sinAcentos(p.nombre()))) {
                crear(new Servicio(null, p.nombre(), null, p.categoria(), p.especialidad(), p.duracionMin(), 0, p.bufferDespuesMin(),
                        null, true, p.modalidad(), true, null, p.soloPacientesExistentes(), null, false, true, 1), loPrestan);
            }
        }
    }

    public void cambiar(UUID id, Servicio s) {
        var antes = servicios.leer(id);
        exigirEspecialidad(s);
        servicios.guardar(con(s, id));
        auditoria.registrarCambio("SERVICIO_EDITADO", "servicio", id, antes, servicios.leer(id));
    }

    public void activar(UUID id, boolean activo) {
        if (servicios.leer(id).activo() != activo) {
            servicios.activar(id, activo);
            auditoria.registrar(activo ? "SERVICIO_ACTIVADO" : "SERVICIO_DESACTIVADO", "servicio", id);
        }
    }

    public List<Prestacion> deProfesional(UUID profesionalId) {
        profesionales.leer(profesionalId);
        return servicios.prestaciones().stream().filter(p -> p.profesionalId().equals(profesionalId)).toList();
    }

    /** Reemplaza toda la lista (PRO-09). */
    public void cambiarDeProfesional(UUID profesionalId, List<Prestacion> nuevas) {
        profesionales.bloquear(profesionalId);
        exigirExistentes(nuevas.stream().map(Prestacion::servicioId).toList());
        if (nuevas.stream().map(Prestacion::servicioId).distinct().count() != nuevas.size()) {
            throw ErrorNegocio.campo("servicios", "Hay un servicio repetido.");
        }
        servicios.quitarTodosDe(profesionalId);
        nuevas.forEach(servicios::asignar);
        auditoria.registrar("SERVICIOS_DE_PROFESIONAL", "profesional", profesionalId, Map.of("cantidad", nuevas.size()));
    }

    private void exigirEspecialidad(Servicio s) {
        organizaciones.exigirEspecialidades(s.especialidad() == null ? List.of() : List.of(s.especialidad()));
    }

    void exigirExistentes(Collection<UUID> ids) {
        var existen = servicios.todos().stream().map(Servicio::id).collect(Collectors.toSet());
        if (!existen.containsAll(ids)) {
            throw ErrorNegocio.noEncontrado();
        }
    }

    private void asignar(UUID servicioId, Collection<UUID> loPrestan) {
        for (UUID profesionalId : Set.copyOf(loPrestan)) {
            profesionales.leer(profesionalId);
            servicios.asignar(new Prestacion(servicioId, profesionalId, null, null));
        }
    }

    private static Servicio con(Servicio s, UUID id) {
        return new Servicio(id, s.nombre(), s.descripcion(), s.categoria(), s.especialidad(), s.duracionMin(), s.bufferAntesMin(),
                s.bufferDespuesMin(), s.precioCentavos(), s.mostrarPrecio(), s.modalidad(), s.visibleOnline(), s.requiereAprobacion(),
                s.soloPacientesExistentes(), s.instruccionesPrevias(), s.nombreSensible(), true, s.version());
    }
}
