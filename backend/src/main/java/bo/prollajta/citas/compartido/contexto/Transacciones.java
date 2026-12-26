package bo.prollajta.citas.compartido.contexto;

import java.util.function.Supplier;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Fija el contexto y abre una transacción con él. Es la forma de trabajar en tareas, eventos y en el login, donde no
 * hay una petición que ya traiga la clínica.
 */
@Component
public class Transacciones {

    private final TransactionTemplate plantilla;

    Transacciones(PlatformTransactionManager gestor) {
        this.plantilla = new TransactionTemplate(gestor);
    }

    public <T> T en(Contexto contexto, Supplier<T> operacion) {
        return ContextoOrganizacion.ejecutar(contexto, () -> plantilla.execute(estado -> operacion.get()));
    }

    public void hacerEn(Contexto contexto, Runnable operacion) {
        en(contexto, () -> {
            operacion.run();
            return null;
        });
    }
}
