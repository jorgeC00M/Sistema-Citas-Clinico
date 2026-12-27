package bo.prollajta.citas.identidad.aplicacion;

import bo.prollajta.citas.auditoria.Auditoria;
import bo.prollajta.citas.auditoria.Auditoria.Registro;
import bo.prollajta.citas.compartido.web.Cursor;
import bo.prollajta.citas.identidad.datos.UsuarioRepositorio;
import bo.prollajta.citas.identidad.dominio.Usuario;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Quién hizo qué en la clínica activa (TRV-15). */
@Service
@Transactional(readOnly = true)
public class ConsultarAuditoria {

    private static final int POR_PAGINA = 30;

    private final Auditoria auditoria;
    private final UsuarioRepositorio usuarios;

    ConsultarAuditoria(Auditoria auditoria, UsuarioRepositorio usuarios) {
        this.auditoria = auditoria;
        this.usuarios = usuarios;
    }

    /** @param quien nulo si lo hizo el sistema */
    public record Hecho(UUID id, Instant creadoEn, @Schema(nullable = true) String quien, String accion) {}

    public record PaginaAuditoria(List<Hecho> datos, @Schema(nullable = true) String siguienteCursor) {}

    public PaginaAuditoria ejecutar(String cursor) {
        var desde = Cursor.de(cursor);
        List<Registro> filas = auditoria.listar(desde.creadoEn(), desde.id(), POR_PAGINA + 1);
        boolean hayMas = filas.size() > POR_PAGINA;
        var pagina = hayMas ? filas.subList(0, POR_PAGINA) : filas;
        Map<UUID, String> nombres = usuarios.findByIdIn(pagina.stream().map(Registro::usuarioId).filter(Objects::nonNull).distinct().toList())
                .stream().collect(Collectors.toMap(Usuario::id, u -> u.superadmin() ? "Soporte de ProLlajta" : u.nombre() + " " + u.apellido()));
        return new PaginaAuditoria(
                pagina.stream().map(r -> new Hecho(r.id(), r.creadoEn(), r.usuarioId() == null ? null : nombres.get(r.usuarioId()), r.accion())).toList(),
                hayMas ? new Cursor(pagina.getLast().creadoEn(), pagina.getLast().id()).texto() : null);
    }
}
