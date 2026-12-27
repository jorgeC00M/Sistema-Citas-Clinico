package bo.prollajta.citas.plataforma;

import bo.prollajta.citas.compartido.error.ErrorNegocio;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

/** Lo que otros módulos pueden saber y pedir de una clínica. */
public interface Organizaciones {

    /** Datos básicos, en orden alfabético. */
    List<Resumen> buscar(Collection<UUID> ids);

    /**
     * Crea la clínica con su prueba gratuita (PLT-01). La transacción ya debe tener como clínica activa {@code id}.
     *
     * @throws bo.prollajta.citas.compartido.error.ErrorNegocio si la especialidad no existe
     */
    void crear(UUID id, Alta datos);

    /**
     * Bloquea la clínica activa hasta terminar la transacción y dice qué puede hacer. Así, dos personas no pueden
     * superar el límite del plan ni quitar a los dos últimos administradores a la vez.
     */
    Operacion bloquear();

    record Resumen(UUID id, String nombre, String slug, String zonaHoraria) {}

    enum Tipo { CONSULTORIO, CLINICA }

    record Alta(String nombre, Tipo tipo, String especialidad, String ciudad, String telefono, String email) {}

    /** Lo mismo que {@link #bloquear()}, solo para mostrarlo. */
    Limites limites();

    /** @throws ErrorNegocio si alguna no está en el catálogo */
    void exigirEspecialidades(Collection<String> codigos);

    /** Minutos que necesita un profesional para ir de una sede a otra (PRO-15). */
    int trasladoMinimoMin();

    /** Un límite nulo significa que no hay. */
    record Operacion(boolean suspendida, Integer maxProfesionales, Integer maxSedes) {

        public void exigirActiva() {
            if (suspendida) {
                throw ErrorNegocio.regla("CLINICA_SUSPENDIDA", "La cuenta de la clínica está suspendida. No se puede agregar personal.");
            }
        }
    }

    /** @param alBajar cuántos profesionales admitirá si está por bajar a Gratis; nulo si no lo está (PLT-08) */
    record Limites(Integer profesionales, Integer alBajar) {}
}
