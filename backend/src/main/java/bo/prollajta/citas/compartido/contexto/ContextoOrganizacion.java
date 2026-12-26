package bo.prollajta.citas.compartido.contexto;

import java.util.UUID;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Contexto de la operación en curso (TRV-01).
 *
 * <p>Usa un {@link ScopedValue}: termina solo al salir del bloque y no se hereda en otros hilos, así que una tarea o
 * un evento que olvide fijarlo no ve ninguna fila, en lugar de ver las de otra clínica.
 */
public final class ContextoOrganizacion {

    private static final ScopedValue<Contexto> ACTUAL = ScopedValue.newInstance();

    private ContextoOrganizacion() {}

    public static Contexto actual() {
        return ACTUAL.orElse(Contexto.VACIO);
    }

    public static UUID organizacionObligatoria() {
        UUID id = actual().organizacionId();
        if (id == null) {
            throw new IllegalStateException("No hay una clínica activa en este contexto");
        }
        return id;
    }

    public static <R, X extends Throwable> R ejecutar(Contexto contexto, ScopedValue.CallableOp<? extends R, X> operacion)
            throws X {
        // La base ya recibió la clínica al abrir la transacción: cambiarla a mitad de camino no tendría efecto.
        if (TransactionSynchronizationManager.isActualTransactionActive() && !contexto.equals(actual())) {
            throw new IllegalStateException("No se puede cambiar de clínica dentro de una transacción");
        }
        return ScopedValue.where(ACTUAL, contexto).call(operacion);
    }
}
