package bo.prollajta.citas.identidad.datos;

import bo.prollajta.citas.identidad.dominio.Membresia;
import java.util.List;
import java.util.UUID;
import org.springframework.data.repository.Repository;

public interface MembresiaRepositorio extends Repository<Membresia, UUID> {

    /** Con {@code Contexto.soloUsuario} devuelve todas sus clínicas; con una clínica activa, solo esa. */
    List<Membresia> findByUsuarioId(UUID usuarioId);
}
