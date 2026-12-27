package bo.prollajta.citas.plataforma.aplicacion;

import bo.prollajta.citas.auditoria.Auditoria;
import bo.prollajta.citas.compartido.archivo.Archivos;
import bo.prollajta.citas.compartido.archivo.Archivos.Archivo;
import bo.prollajta.citas.compartido.archivo.Archivos.Uso;
import bo.prollajta.citas.compartido.contexto.ContextoOrganizacion;
import bo.prollajta.citas.compartido.error.ErrorNegocio;
import bo.prollajta.citas.plataforma.Organizaciones.Tipo;
import bo.prollajta.citas.plataforma.datos.ClinicaRepositorio;
import bo.prollajta.citas.plataforma.datos.SuscripcionRepositorio;
import bo.prollajta.citas.plataforma.dominio.Clinica;
import bo.prollajta.citas.plataforma.dominio.Clinica.Modulo;
import bo.prollajta.citas.plataforma.dominio.Clinica.Perfil;
import bo.prollajta.citas.plataforma.dominio.DireccionWeb;
import bo.prollajta.citas.plataforma.dominio.Reglas;
import bo.prollajta.citas.plataforma.dominio.Suscripcion;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Los datos y las reglas de la clínica activa. */
@Service
@Transactional
public class MiClinica {

    private final ClinicaRepositorio clinicas;
    private final SuscripcionRepositorio suscripciones;
    private final Archivos archivos;
    private final Auditoria auditoria;
    private final Clock reloj;

    MiClinica(ClinicaRepositorio clinicas, SuscripcionRepositorio suscripciones, Archivos archivos, Auditoria auditoria, Clock reloj) {
        this.clinicas = clinicas;
        this.suscripciones = suscripciones;
        this.archivos = archivos;
        this.auditoria = auditoria;
        this.reloj = reloj;
    }

    /** Lo que el panel necesita saber para cualquier miembro del equipo. */
    public Situacion situacion() {
        var clinica = clinicas.leer(id());
        var suscripcion = suscripciones.leer(id());
        var funciones = suscripciones.plan(suscripcion.plan()).funciones();
        return new Situacion(clinica.estado(), clinica.datosCompletadosEn() != null, suscripcion.estado(),
                suscripcion.graciaHasta() != null ? suscripcion.graciaHasta() : suscripcion.fin(),
                funciones, clinica.modulos().stream().filter(m -> funciones.contains(m.name())).toList());
    }

    /** @param vence cuándo pasa a Gratis o se acaba lo pagado; nulo en el plan gratis */
    public record Situacion(Clinica.Estado estado, boolean datosCompletos, Suscripcion.Estado suscripcion, Instant vence,
            List<String> funciones, List<Modulo> modulos) {}

    public Clinica datos() {
        return clinicas.leer(id());
    }

    public Instant ahora() {
        return reloj.instant();
    }

    public Clinica cambiar(Datos d) {
        clinicas.perfilDe(d.especialidad()).orElseThrow(() -> ErrorNegocio.campo("especialidad", "Elige una especialidad."));
        var c = clinicas.leer(id());
        clinicas.guardarDatos(new Clinica(c.id(), d.nombre(), c.slug(), d.tipo(), d.perfil(), d.especialidad(), d.ciudad(),
                d.telefono(), d.email(), d.nit(), d.razonSocial(), d.modulos(), c.logoId(), c.zonaHoraria(), c.estado(),
                c.motivoSuspension(), c.slugCambiadoEn(), c.datosCompletadosEn(), c.creadoEn(), d.version()), reloj.instant());
        auditoria.registrarCambio("CLINICA_EDITADA", "organizacion", c.id(), de(c), d);
        return clinicas.leer(id());
    }

    public record Datos(String nombre, Tipo tipo, Perfil perfil, String especialidad, String ciudad, String telefono,
            String email, String nit, String razonSocial, List<Modulo> modulos, int version) {}

    private static Datos de(Clinica c) {
        return new Datos(c.nombre(), c.tipo(), c.perfil(), c.especialidad(), c.ciudad(), c.telefono(), c.email(), c.nit(),
                c.razonSocial(), c.modulos(), c.version());
    }

    public Clinica cambiarDireccionWeb(String nueva) {
        var ahora = reloj.instant();
        var c = clinicas.bloquear(id());
        if (c.slug().equals(nueva)) {
            return c;
        }
        if (c.slugEditableDesde(ahora) != null) {
            throw ErrorNegocio.regla("CAMBIO_RECIENTE", "Solo puedes cambiar la dirección una vez cada 30 días.");
        }
        if (!clinicas.slugLibre(nueva, c.id())) {
            throw ErrorNegocio.campo("slug", "Esa dirección ya está en uso. Prueba con otra.");
        }
        clinicas.cambiarSlug(c, nueva, ahora, ahora.plus(DireccionWeb.REDIRECCION));
        auditoria.registrar("DIRECCION_WEB_CAMBIADA", "organizacion", c.id(), Map.of("antes", c.slug(), "despues", nueva));
        return clinicas.leer(id());
    }

    public void cambiarLogo(byte[] imagen) {
        var anterior = clinicas.bloquear(id()).logoId();
        clinicas.ponerLogo(id(), archivos.guardar(Uso.LOGO, imagen));
        borrar(anterior);
        auditoria.registrar("LOGO_CAMBIADO", "organizacion", id());
    }

    public void quitarLogo() {
        var anterior = clinicas.bloquear(id()).logoId();
        clinicas.ponerLogo(id(), null);
        borrar(anterior);
        auditoria.registrar("LOGO_QUITADO", "organizacion", id());
    }

    public Archivo logo() {
        var logoId = clinicas.leer(id()).logoId();
        return archivos.leer(logoId, Uso.LOGO).orElseThrow(ErrorNegocio::noEncontrado);
    }

    private void borrar(UUID archivoId) {
        if (archivoId != null) {
            archivos.borrar(archivoId);
        }
    }

    public Reglas reglas() {
        return clinicas.reglas(id());
    }

    public Reglas cambiarReglas(Reglas nuevas) {
        var antes = clinicas.reglas(id());
        clinicas.guardarReglas(id(), nuevas);
        auditoria.registrarCambio("REGLAS_EDITADAS", "organizacion", id(), antes, nuevas);
        return clinicas.reglas(id());
    }

    private static UUID id() {
        return ContextoOrganizacion.organizacionObligatoria();
    }
}
