package bo.prollajta.citas.plataforma.dominio;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;

/** Una clínica en la lista del superadministrador. */
public record Fila(UUID id, String nombre, String slug, @Schema(nullable = true) String ciudad, Clinica.Estado estado,
        Instant creadoEn, String plan, Suscripcion.Estado estadoSuscripcion, @Schema(nullable = true) Instant fin,
        boolean pagoEnRevision) {}
