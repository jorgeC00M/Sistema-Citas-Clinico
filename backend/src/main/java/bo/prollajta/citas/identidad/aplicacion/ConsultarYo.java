package bo.prollajta.citas.identidad.aplicacion;

import bo.prollajta.citas.compartido.contexto.Contexto;
import bo.prollajta.citas.compartido.contexto.ContextoOrganizacion;
import bo.prollajta.citas.compartido.contexto.Transacciones;
import bo.prollajta.citas.compartido.error.ErrorNegocio;
import bo.prollajta.citas.identidad.datos.MembresiaRepositorio;
import bo.prollajta.citas.identidad.datos.UsuarioRepositorio;
import bo.prollajta.citas.identidad.dominio.Membresia;
import bo.prollajta.citas.identidad.dominio.Permiso;
import bo.prollajta.citas.identidad.dominio.Rol;
import bo.prollajta.citas.plataforma.Organizaciones;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** Quién soy, en qué clínica estoy y a cuáles puedo cambiar. */
@Service
public class ConsultarYo {

    private final Transacciones transacciones;
    private final UsuarioRepositorio usuarios;
    private final MembresiaRepositorio membresias;
    private final Organizaciones organizaciones;

    ConsultarYo(Transacciones transacciones, UsuarioRepositorio usuarios, MembresiaRepositorio membresias, Organizaciones organizaciones) {
        this.transacciones = transacciones;
        this.usuarios = usuarios;
        this.membresias = membresias;
        this.organizaciones = organizaciones;
    }

    public Yo ejecutar() {
        var contexto = ContextoOrganizacion.actual();
        return transacciones.en(Contexto.soloUsuario(contexto.usuarioId()), () -> {
            var usuario = usuarios.findById(contexto.usuarioId()).orElseThrow(ErrorNegocio::sesionVencida);
            var activas = membresias.findByUsuarioId(usuario.id()).stream().filter(Membresia::activa).toList();
            var clinicas = organizaciones.buscar(activas.stream().map(Membresia::organizacionId).toList()).stream()
                    .map(o -> new Clinica(o.id(), o.nombre(), o.zonaHoraria(), rolesEn(activas, o.id())))
                    .toList();
            var permisos = activas.stream().filter(m -> m.organizacionId().equals(contexto.organizacionId())).findFirst()
                    .map(m -> Permiso.codigosDe(m.roles())).orElse(List.of());
            return new Yo(usuario.id(), usuario.nombre(), usuario.apellido(), usuario.email(), usuario.emailVerificado(),
                    usuario.superadmin(), contexto.organizacionId(), permisos, clinicas);
        });
    }

    private static List<Rol> rolesEn(List<Membresia> membresias, UUID organizacionId) {
        return membresias.stream().filter(m -> m.organizacionId().equals(organizacionId)).findFirst().orElseThrow().roles();
    }

    /**
     * @param clinicaActivaId nulo si todavía no eligió
     * @param permisos los que tiene en la clínica activa; sirven para ocultar botones, el servidor siempre vuelve a revisar
     */
    public record Yo(UUID id, String nombre, String apellido, String email, boolean emailVerificado, boolean superadmin,
            @Schema(nullable = true) UUID clinicaActivaId, List<String> permisos, List<Clinica> clinicas) {}

    public record Clinica(UUID id, String nombre, String zonaHoraria, List<Rol> roles) {}
}
