package bo.prollajta.citas.identidad.datos;

import bo.prollajta.citas.identidad.dominio.Usuario;
import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

public interface UsuarioRepositorio extends Repository<Usuario, UUID> {

    @Query(value = "select * from usuario where email = cast(:email as citext)", nativeQuery = true)
    Optional<Usuario> porEmail(String email);

    /** Al instante, para que lo que se guarda por JDBC en la misma transacción ya pueda referirse a él. */
    Usuario saveAndFlush(Usuario usuario);

    Optional<Usuario> findById(UUID id);

    List<Usuario> findByIdIn(Collection<UUID> ids);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from Usuario u where u.id = :id")
    Optional<Usuario> bloquear(UUID id);
}
