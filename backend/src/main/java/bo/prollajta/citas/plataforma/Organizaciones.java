package bo.prollajta.citas.plataforma;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface Organizaciones {

    /** Datos básicos, en orden alfabético. */
    List<Resumen> buscar(Collection<UUID> ids);

    record Resumen(UUID id, String nombre, String slug, String zonaHoraria) {}
}
