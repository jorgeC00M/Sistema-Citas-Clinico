package bo.prollajta.citas.profesionales.dominio;

import java.util.UUID;

/**
 * @param precioCentavos nulo = a consultar
 * @param requiereAprobacion nulo = lo que diga la configuración de la clínica
 */
public record Servicio(UUID id, String nombre, String descripcion, String categoria, String especialidad, int duracionMin,
        int bufferAntesMin, int bufferDespuesMin, Integer precioCentavos, boolean mostrarPrecio, Modalidad modalidad,
        boolean visibleOnline, Boolean requiereAprobacion, boolean soloPacientesExistentes, String instruccionesPrevias,
        boolean nombreSensible, boolean activo, int version) {

    /** Quién lo presta, con su duración y precio propios si los tiene (PRO-09). */
    public record Prestacion(UUID servicioId, UUID profesionalId, Integer duracionMin, Integer precioCentavos) {}

    public record Plantilla(int id, String especialidad, String nombre, String categoria, int duracionMin, int bufferDespuesMin,
            Modalidad modalidad, boolean soloPacientesExistentes) {}
}
