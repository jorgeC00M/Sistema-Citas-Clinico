package bo.prollajta.citas.plataforma.aplicacion;

import bo.prollajta.citas.compartido.Ids;
import bo.prollajta.citas.compartido.contexto.ContextoOrganizacion;
import bo.prollajta.citas.compartido.error.ErrorNegocio;
import bo.prollajta.citas.plataforma.Organizaciones;
import bo.prollajta.citas.plataforma.datos.ClinicaRepositorio;
import bo.prollajta.citas.plataforma.datos.SuscripcionRepositorio;
import bo.prollajta.citas.plataforma.dominio.Clinica;
import bo.prollajta.citas.plataforma.dominio.DireccionWeb;
import bo.prollajta.citas.plataforma.dominio.Suscripcion;
import java.time.Clock;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Lo que `plataforma` ofrece a los demás módulos. */
@Service
@Transactional(propagation = Propagation.MANDATORY)
class OrganizacionesServicio implements Organizaciones {

    private final ClinicaRepositorio clinicas;
    private final SuscripcionRepositorio suscripciones;
    private final Clock reloj;

    OrganizacionesServicio(ClinicaRepositorio clinicas, SuscripcionRepositorio suscripciones, Clock reloj) {
        this.clinicas = clinicas;
        this.suscripciones = suscripciones;
        this.reloj = reloj;
    }

    @Override
    public List<Resumen> buscar(Collection<UUID> ids) {
        return clinicas.resumenes(ids);
    }

    @Override
    public void crear(UUID id, Alta datos) {
        var perfil = clinicas.perfilDe(datos.especialidad())
                .orElseThrow(() -> ErrorNegocio.campo("especialidad", "Elige una especialidad."));
        var ahora = reloj.instant();
        clinicas.crear(new Clinica(id, datos.nombre(), slugLibre(datos.nombre()), datos.tipo(), perfil, datos.especialidad(),
                datos.ciudad(), datos.telefono(), datos.email(), null, null, perfil.modulosIniciales(), null, null,
                Clinica.Estado.ACTIVA, null, null, null, ahora, 1));
        suscripciones.guardar(Suscripcion.prueba(id, datos.tipo(), ahora));
    }

    private String slugLibre(String nombre) {
        String base = DireccionWeb.sugerir(nombre);
        for (int n = 1; n < 100; n++) {
            String intento = n == 1 ? base : base + "-" + n;
            if (clinicas.slugLibre(intento, null)) {
                return intento;
            }
        }
        return base + "-" + Ids.nuevo().toString().substring(30);
    }

    @Override
    public Operacion bloquear() {
        UUID id = ContextoOrganizacion.organizacionObligatoria();
        var suscripcion = suscripciones.bloquear(id);
        var plan = suscripciones.plan(suscripcion.plan());
        return new Operacion(clinicas.leer(id).estado() != Clinica.Estado.ACTIVA, plan.maxProfesionales(), plan.maxSedes());
    }

    @Override
    public Limites limites() {
        var suscripcion = suscripciones.leer(ContextoOrganizacion.organizacionObligatoria());
        return new Limites(suscripciones.plan(suscripcion.plan()).maxProfesionales(),
                suscripcion.porBajar(reloj.instant()) ? suscripciones.plan(Suscripcion.PLAN_GRATIS).maxProfesionales() : null);
    }

    @Override
    public void exigirEspecialidades(Collection<String> codigos) {
        if (codigos.stream().anyMatch(c -> clinicas.perfilDe(c).isEmpty())) {
            throw ErrorNegocio.campo("especialidades", "Elige una especialidad de la lista.");
        }
    }

    @Override
    public int trasladoMinimoMin() {
        return clinicas.reglas(ContextoOrganizacion.organizacionObligatoria()).trasladoMinimoMin();
    }
}
