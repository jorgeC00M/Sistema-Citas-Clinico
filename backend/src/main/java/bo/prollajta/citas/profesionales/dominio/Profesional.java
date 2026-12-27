package bo.prollajta.citas.profesionales.dominio;

import java.util.List;
import java.util.UUID;

/** @param horarioVersion cambia con cada edición del horario, para no pisar la de otra persona */
public record Profesional(UUID id, UUID usuarioId, String nombrePublico, String titulo, List<String> especialidades,
        String matricula, String colegio, String biografia, List<String> idiomas, UUID fotoId, String slug, String color,
        boolean visibleOnline, boolean aceptaNuevosPacientes, boolean activo, boolean preferente, int version, int horarioVersion) {

    /** Lo que se edita en el formulario. */
    public record Datos(String nombrePublico, String titulo, List<String> especialidades, String matricula, String colegio,
            String biografia, List<String> idiomas, String color, boolean visibleOnline, boolean aceptaNuevosPacientes, int version) {}

    public Datos datos() {
        return new Datos(nombrePublico, titulo, especialidades, matricula, colegio, biografia, idiomas, color, visibleOnline,
                aceptaNuevosPacientes, version);
    }
}
