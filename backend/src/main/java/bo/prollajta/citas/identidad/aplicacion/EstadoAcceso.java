package bo.prollajta.citas.identidad.aplicacion;

import bo.prollajta.citas.compartido.contexto.Contexto;
import bo.prollajta.citas.compartido.contexto.Transacciones;
import bo.prollajta.citas.identidad.datos.MembresiaRepositorio;
import bo.prollajta.citas.identidad.datos.SesionRepositorio;
import bo.prollajta.citas.identidad.datos.UsuarioRepositorio;
import bo.prollajta.citas.identidad.dominio.Membresia;
import bo.prollajta.citas.identidad.dominio.Usuario;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import java.time.Duration;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Dice si un access token sigue valiendo (USR-03, USR-13). Se consulta en cada petición, con caché en memoria que se
 * borra al cambiar algo del usuario.
 *
 * <p>La clave de la caché es el usuario y no la clínica: guarda solo sus propias membresías, nunca datos del negocio.
 */
@Component
public class EstadoAcceso {

    private final Transacciones transacciones;
    private final UsuarioRepositorio usuarios;
    private final MembresiaRepositorio membresias;
    private final SesionRepositorio sesiones;
    private final Cache<UUID, Foto> fotos =
            Caffeine.newBuilder().maximumSize(20_000).expireAfterWrite(Duration.ofMinutes(1)).build();

    EstadoAcceso(Transacciones transacciones, UsuarioRepositorio usuarios, MembresiaRepositorio membresias, SesionRepositorio sesiones) {
        this.transacciones = transacciones;
        this.usuarios = usuarios;
        this.membresias = membresias;
        this.sesiones = sesiones;
    }

    /** @param organizacionId nulo si el token todavía no tiene clínica */
    public boolean vale(UUID usuarioId, UUID sesionId, UUID organizacionId, int permisosVersion, boolean superadmin) {
        Foto foto = fotos.get(usuarioId, this::leer);
        return foto.activo()
                && foto.sesiones().contains(sesionId)
                && (!superadmin || foto.superadmin())
                && (organizacionId == null || Integer.valueOf(permisosVersion).equals(foto.versiones().get(organizacionId)));
    }

    /** Llamar en todo cambio de sesiones, estado o permisos del usuario. Actúa al confirmarse la transacción. */
    public void olvidar(UUID usuarioId) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    fotos.invalidate(usuarioId);
                }
            });
        } else {
            fotos.invalidate(usuarioId);
        }
    }

    private Foto leer(UUID usuarioId) {
        return transacciones.en(Contexto.soloUsuario(usuarioId), () -> new Foto(
                usuarios.findById(usuarioId).filter(Usuario::activo).isPresent(),
                usuarios.findById(usuarioId).filter(Usuario::superadmin).isPresent(),
                membresias.findByUsuarioId(usuarioId).stream()
                        .filter(Membresia::activa)
                        .collect(Collectors.toMap(Membresia::organizacionId, Membresia::permisosVersion)),
                Set.copyOf(sesiones.idsAbiertas(usuarioId))));
    }

    private record Foto(boolean activo, boolean superadmin, Map<UUID, Integer> versiones, Set<UUID> sesiones) {}
}
