package bo.prollajta.citas.identidad.datos;

import bo.prollajta.citas.identidad.dominio.Usuario;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

public interface UsuarioRepositorio extends Repository<Usuario, UUID> {

    @Query(value = "select * from usuario where email = cast(:email as citext)", nativeQuery = true)
    Optional<Usuario> porEmail(String email);

    Optional<Usuario> findById(UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from Usuario u where u.id = :id")
    Optional<Usuario> bloquear(UUID id);
}
