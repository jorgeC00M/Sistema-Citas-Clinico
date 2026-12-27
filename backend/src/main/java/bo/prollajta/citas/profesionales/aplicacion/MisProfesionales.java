package bo.prollajta.citas.profesionales.aplicacion;

import bo.prollajta.citas.auditoria.Auditoria;
import bo.prollajta.citas.compartido.Ids;
import bo.prollajta.citas.compartido.Textos;
import bo.prollajta.citas.compartido.archivo.Archivos;
import bo.prollajta.citas.compartido.archivo.Archivos.Archivo;
import bo.prollajta.citas.compartido.archivo.Archivos.Uso;
import bo.prollajta.citas.compartido.contexto.ContextoOrganizacion;
import bo.prollajta.citas.compartido.error.ErrorNegocio;
import bo.prollajta.citas.plataforma.Organizaciones;
import bo.prollajta.citas.plataforma.Organizaciones.Limites;
import bo.prollajta.citas.profesionales.Profesionales;
import bo.prollajta.citas.profesionales.datos.ProfesionalRepositorio;
import bo.prollajta.citas.profesionales.datos.SedeRepositorio;
import bo.prollajta.citas.profesionales.dominio.Departamento;
import bo.prollajta.citas.profesionales.dominio.Profesional;
import bo.prollajta.citas.profesionales.dominio.Profesional.Datos;
import bo.prollajta.citas.profesionales.dominio.Sede;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Quiénes atienden en la clínica activa (PRO-01 a PRO-04).
 *
 * <p>Lo que cuenta para el límite del plan son los perfiles activos, tengan o no usuario (USR-12).
 */
@Service
@Transactional
public class MisProfesionales implements Profesionales {

    private static final List<String> COLORES =
            List.of("#0f766e", "#1d4ed8", "#b45309", "#7e22ce", "#be123c", "#15803d", "#0e7490", "#a21caf");

    private final ProfesionalRepositorio profesionales;
    private final SedeRepositorio sedes;
    private final Organizaciones organizaciones;
    private final Calendario calendario;
    private final Archivos archivos;
    private final Auditoria auditoria;

    MisProfesionales(ProfesionalRepositorio profesionales, SedeRepositorio sedes, Organizaciones organizaciones,
            Calendario calendario, Archivos archivos, Auditoria auditoria) {
        this.profesionales = profesionales;
        this.sedes = sedes;
        this.organizaciones = organizaciones;
        this.calendario = calendario;
        this.archivos = archivos;
        this.auditoria = auditoria;
    }

    // ------------------------------------------------ para los demás módulos

    @Override
    public void prepararClinica(String ciudad) {
        sedes.crear(new Sede(Ids.nuevo(), "Sede principal", null, null, ciudad, Departamento.de(ciudad), null, null, null, null,
                calendario.zona().getId(), null, true, 1));
    }

    @Override
    public UUID crear(String nombre) {
        return crear(null, new Datos(nombre, null, List.of(), null, null, null, List.of(), null, true, true, 1));
    }

    @Override
    public void darPerfil(UUID usuarioId, String nombre) {
        var actual = profesionales.deUsuario(usuarioId).orElse(null);
        if (actual == null) {
            crear(usuarioId, new Datos(nombre, null, List.of(), null, null, null, List.of(), null, true, true, 1));
        } else if (!actual.activo()) {
            activar(actual.id());
        }
    }

    @Override
    public boolean sinUsuario(UUID profesionalId) {
        return profesionales.buscar(profesionalId).filter(p -> p.usuarioId() == null).isPresent();
    }

    @Override
    public void vincular(UUID profesionalId, UUID usuarioId) {
        profesionales.vincular(profesionalId, usuarioId);
    }

    @Override
    public boolean esDe(UUID profesionalId, UUID usuarioId) {
        return profesionales.buscar(profesionalId).filter(p -> usuarioId.equals(p.usuarioId())).isPresent();
    }

    // ------------------------------------------------------------- en el panel

    /** @param recibeCitas falso si está inactivo o si excede lo que admite el plan (PLT-08) */
    public record Ficha(Profesional profesional, boolean soyYo, boolean recibeCitas) {}

    public record Lista(List<Ficha> fichas, Limites limites) {}

    public Lista listar() {
        var limites = organizaciones.limites();
        var todos = profesionales.todos();
        var yo = ContextoOrganizacion.actual().usuarioId();
        Set<UUID> reciben = todos.stream().filter(Profesional::activo)
                .sorted(Comparator.comparing(Profesional::preferente).reversed())
                .limit(limites.profesionales() == null ? Integer.MAX_VALUE : limites.profesionales())
                .map(Profesional::id).collect(Collectors.toSet());
        return new Lista(todos.stream().map(p -> new Ficha(p, yo.equals(p.usuarioId()), reciben.contains(p.id()))).toList(), limites);
    }

    public Ficha ver(UUID id) {
        return listar().fichas().stream().filter(f -> f.profesional().id().equals(id)).findFirst().orElseThrow(ErrorNegocio::noEncontrado);
    }

    public Ficha agregar(Datos d) {
        return ver(crear(null, d));
    }

    public Ficha cambiar(UUID id, Datos d) {
        var antes = profesionales.leer(id).datos();
        organizaciones.exigirEspecialidades(d.especialidades());
        profesionales.guardar(id, d);
        auditoria.registrarCambio("PROFESIONAL_EDITADO", "profesional", id, antes, d);
        return ver(id);
    }

    /** Sus citas ya dadas no cambian: qué hacer con ellas llega con la agenda (PRO-04, en M4). */
    public void desactivar(UUID id) {
        organizaciones.bloquear();
        if (profesionales.leer(id).activo()) {
            profesionales.activar(id, false);
            auditoria.registrar("PROFESIONAL_DESACTIVADO", "profesional", id);
        }
    }

    public void activar(UUID id) {
        if (!profesionales.leer(id).activo()) {
            exigirCupo();
            profesionales.activar(id, true);
            auditoria.registrar("PROFESIONAL_ACTIVADO", "profesional", id);
        }
    }

    /** Quiénes siguen recibiendo citas cuando el plan admite menos de los que hay (PLT-08). */
    public void preferir(Set<UUID> ids) {
        organizaciones.bloquear();
        var limites = organizaciones.limites();
        Integer maximo = limites.alBajar() != null ? limites.alBajar() : limites.profesionales();
        if (maximo != null && ids.size() > maximo) {
            throw ErrorNegocio.campo("profesionales", "Elige " + maximo + " como máximo.");
        }
        ids.forEach(profesionales::leer);
        profesionales.preferir(ids);
        auditoria.registrar("PROFESIONALES_PREFERIDOS", "organizacion", ContextoOrganizacion.organizacionObligatoria());
    }

    public void cambiarFoto(UUID id, byte[] imagen) {
        var anterior = profesionales.bloquear(id).fotoId();
        profesionales.ponerFoto(id, archivos.guardar(Uso.FOTO, imagen));
        borrarFoto(anterior);
    }

    public void quitarFoto(UUID id) {
        var anterior = profesionales.bloquear(id).fotoId();
        profesionales.ponerFoto(id, null);
        borrarFoto(anterior);
    }

    public Archivo foto(UUID id) {
        return archivos.leer(profesionales.leer(id).fotoId(), Uso.FOTO).orElseThrow(ErrorNegocio::noEncontrado);
    }

    private void borrarFoto(UUID archivoId) {
        if (archivoId != null) {
            archivos.borrar(archivoId);
        }
    }

    private UUID crear(UUID usuarioId, Datos d) {
        exigirCupo();
        organizaciones.exigirEspecialidades(d.especialidades());
        UUID id = Ids.nuevo();
        var todos = profesionales.todos();
        String color = d.color() != null ? d.color() : COLORES.get(todos.size() % COLORES.size());
        profesionales.crear(id, usuarioId, enlaceLibre(d.nombrePublico(), todos), new Datos(d.nombrePublico(), d.titulo(),
                d.especialidades(), d.matricula(), d.colegio(), d.biografia(), d.idiomas(), color, d.visibleOnline(),
                d.aceptaNuevosPacientes(), 1));
        auditoria.registrar("PROFESIONAL_CREADO", "profesional", id);
        return id;
    }

    private static String enlaceLibre(String nombre, List<Profesional> todos) {
        var usados = todos.stream().map(Profesional::slug).collect(Collectors.toSet());
        String sugerido = Textos.paraEnlace(nombre, 50);
        String base = sugerido.isEmpty() ? "profesional" : sugerido;
        String libre = base;
        for (int n = 2; usados.contains(libre); n++) {
            libre = base + "-" + n;
        }
        return libre;
    }

    private void exigirCupo() {
        var clinica = organizaciones.bloquear();
        clinica.exigirActiva();
        Integer maximo = clinica.maxProfesionales();
        if (maximo != null && profesionales.todos().stream().filter(Profesional::activo).count() >= maximo) {
            throw ErrorNegocio.regla("LIMITE_DEL_PLAN", "Tu plan incluye " + (maximo == 1 ? "1 profesional" : maximo + " profesionales")
                    + ". Cambia de plan o desactiva a alguien para agregar más.");
        }
    }
}
