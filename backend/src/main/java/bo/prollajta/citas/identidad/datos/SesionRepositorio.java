package bo.prollajta.citas.identidad.datos;

import bo.prollajta.citas.identidad.dominio.Sesion;
import bo.prollajta.citas.identidad.dominio.SesionToken;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

public interface SesionRepositorio extends Repository<Sesion, UUID> {

    Sesion save(Sesion sesion);

    /**
     * Toda rotación o cierre bloquea primero la sesión. Así, un token robado y el legítimo que llegan juntos se
     * atienden uno después del otro.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Sesion s where s.id = (select t.sesionId from SesionToken t where t.tokenHash = :hash)")
    Optional<Sesion> bloquearPorToken(byte[] hash);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Sesion s where s.id = :id")
    Optional<Sesion> bloquear(UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Sesion s where s.usuarioId = :usuarioId and s.revocadoEn is null order by s.id")
    List<Sesion> bloquearAbiertas(UUID usuarioId);

    @Query("select s.id from Sesion s where s.usuarioId = :usuarioId and s.revocadoEn is null")
    List<UUID> idsAbiertas(UUID usuarioId);

    @Query("select t from SesionToken t where t.tokenHash = :hash")
    SesionToken token(byte[] hash);
}
