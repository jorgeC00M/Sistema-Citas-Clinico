package bo.prollajta.citas.identidad.aplicacion;

import bo.prollajta.citas.auditoria.Auditoria;
import bo.prollajta.citas.compartido.Ids;
import bo.prollajta.citas.compartido.contexto.Contexto;
import bo.prollajta.citas.compartido.contexto.Transacciones;
import bo.prollajta.citas.compartido.error.ErrorNegocio;
import bo.prollajta.citas.identidad.datos.MembresiaRepositorio;
import bo.prollajta.citas.identidad.datos.UsuarioRepositorio;
import bo.prollajta.citas.identidad.dominio.Membresia;
import bo.prollajta.citas.identidad.dominio.Rol;
import bo.prollajta.citas.identidad.dominio.Usuario;
import bo.prollajta.citas.plataforma.Organizaciones;
import bo.prollajta.citas.plataforma.Organizaciones.Alta;
import bo.prollajta.citas.plataforma.Organizaciones.Tipo;
import bo.prollajta.citas.profesionales.Profesionales;
import java.util.List;
import org.springframework.stereotype.Service;

/** Alta de una clínica y de su dueño (PLT-01). O se crea todo, o nada. */
@Service
public class Registrar {

    private final Transacciones transacciones;
    private final UsuarioRepositorio usuarios;
    private final MembresiaRepositorio membresias;
    private final Organizaciones organizaciones;
    private final Profesionales profesionales;
    private final Contrasenas contrasenas;
    private final VerificarEmail verificar;
    private final Auditoria auditoria;

    Registrar(Transacciones transacciones, UsuarioRepositorio usuarios, MembresiaRepositorio membresias,
            Organizaciones organizaciones, Profesionales profesionales, Contrasenas contrasenas, VerificarEmail verificar, Auditoria auditoria) {
        this.transacciones = transacciones;
        this.usuarios = usuarios;
        this.membresias = membresias;
        this.organizaciones = organizaciones;
        this.profesionales = profesionales;
        this.contrasenas = contrasenas;
        this.verificar = verificar;
        this.auditoria = auditoria;
    }

    public record Datos(String nombre, String apellido, String email, String telefono, String password, String clinica,
            Tipo tipo, String especialidad, String ciudad) {

        @Override
        public String toString() {
            return "Datos[ocultos]";
        }
    }

    public void ejecutar(Datos d) {
        if (usuarios.porEmail(d.email()).isPresent()) {
            throw ErrorNegocio.conflicto("EMAIL_REGISTRADO", "Ya hay una cuenta con ese correo. Ingresa o recupera tu contraseña.");
        }
        String hash = contrasenas.codificar(d.password());
        var clinicaId = Ids.nuevo();
        var usuarioId = Ids.nuevo();
        transacciones.hacerEn(Contexto.de(clinicaId, usuarioId), () -> {
            organizaciones.crear(clinicaId, new Alta(d.clinica(), d.tipo(), d.especialidad(), d.ciudad(), d.telefono(), d.email()));
            var usuario = usuarios.saveAndFlush(new Usuario(usuarioId, d.email(), d.nombre(), d.apellido(), d.telefono(), hash));
            // En un consultorio, el dueño es también quien atiende. En una clínica lo decide después, en Equipo.
            var roles = d.tipo() == Tipo.CONSULTORIO ? List.of(Rol.ADMIN, Rol.PROFESIONAL) : List.of(Rol.ADMIN);
            profesionales.prepararClinica(d.ciudad());
            if (roles.contains(Rol.PROFESIONAL)) {
                profesionales.darPerfil(usuarioId, d.nombre() + " " + d.apellido());
            }
            membresias.save(new Membresia(usuarioId, clinicaId, roles));
            auditoria.registrar("CLINICA_REGISTRADA", "organizacion", clinicaId);
            verificar.enviar(usuario);
        });
    }
}
