package bo.prollajta.citas.profesionales.aplicacion;

import bo.prollajta.citas.auditoria.Auditoria;
import bo.prollajta.citas.compartido.Ids;
import bo.prollajta.citas.compartido.error.ErrorNegocio;
import bo.prollajta.citas.plataforma.Organizaciones;
import bo.prollajta.citas.profesionales.datos.HorarioRepositorio;
import bo.prollajta.citas.profesionales.datos.SedeRepositorio;
import bo.prollajta.citas.profesionales.dominio.Sede;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Dónde atiende la clínica activa (PRO-05). */
@Service
@Transactional
public class MisSedes {

    private final SedeRepositorio sedes;
    private final HorarioRepositorio horarios;
    private final Organizaciones organizaciones;
    private final Calendario calendario;
    private final Auditoria auditoria;

    MisSedes(SedeRepositorio sedes, HorarioRepositorio horarios, Organizaciones organizaciones, Calendario calendario, Auditoria auditoria) {
        this.sedes = sedes;
        this.horarios = horarios;
        this.organizaciones = organizaciones;
        this.calendario = calendario;
        this.auditoria = auditoria;
    }

    public List<Sede> todas() {
        return sedes.todas();
    }

    /** @param s su identificador, zona, estado y versión no se usan */
    public Sede crear(Sede s) {
        exigirCupo();
        var nueva = con(s, Ids.nuevo(), calendario.zona().getId(), 1);
        sedes.crear(nueva);
        auditoria.registrar("SEDE_CREADA", "sede", nueva.id());
        return sedes.leer(nueva.id());
    }

    public Sede cambiar(UUID id, Sede s) {
        var antes = sedes.leer(id);
        sedes.guardar(con(s, id, antes.zonaHoraria(), s.version()));
        var despues = sedes.leer(id);
        auditoria.registrarCambio("SEDE_EDITADA", "sede", id, antes, despues);
        return despues;
    }

    public void desactivar(UUID id) {
        organizaciones.bloquear();
        if (!sedes.leer(id).activa()) {
            return;
        }
        if (sedes.todas().stream().filter(Sede::activa).count() == 1) {
            throw ErrorNegocio.regla("ULTIMA_SEDE", "La clínica necesita al menos una sede.");
        }
        if (horarios.usaSede(id, calendario.hoy())) {
            throw ErrorNegocio.regla("SEDE_CON_HORARIOS", "Hay profesionales con horario en esta sede. Cambia antes sus horarios.");
        }
        sedes.activar(id, false);
        auditoria.registrar("SEDE_DESACTIVADA", "sede", id);
    }

    public void activar(UUID id) {
        if (sedes.leer(id).activa()) {
            return;
        }
        exigirCupo();
        sedes.activar(id, true);
        auditoria.registrar("SEDE_ACTIVADA", "sede", id);
    }

    private void exigirCupo() {
        Integer maximo = organizaciones.bloquear().maxSedes();
        if (maximo != null && sedes.todas().stream().filter(Sede::activa).count() >= maximo) {
            throw ErrorNegocio.regla("LIMITE_DEL_PLAN", "Tu plan incluye " + (maximo == 1 ? "1 sede" : maximo + " sedes")
                    + ". Cambia de plan para agregar más.");
        }
    }

    private static Sede con(Sede s, UUID id, String zona, int version) {
        return new Sede(id, s.nombre(), s.direccion(), s.referencia(), s.ciudad(), s.departamento(), s.latitud(), s.longitud(),
                s.telefono(), s.whatsapp(), zona, s.instruccionesLlegada(), true, version);
    }
}
