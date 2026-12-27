package bo.prollajta.citas.identidad.datos;

import bo.prollajta.citas.identidad.dominio.Membresia;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.repository.Repository;

public interface MembresiaRepositorio extends Repository<Membresia, UUID> {

    Membresia save(Membresia membresia);

    /** Con {@code Contexto.soloUsuario} devuelve todas sus clínicas; con una clínica activa, solo esa. */
    List<Membresia> findByUsuarioId(UUID usuarioId);

    List<Membresia> findByOrganizacionId(UUID organizacionId);

    Optional<Membresia> findByIdAndOrganizacionId(UUID id, UUID organizacionId);
}
