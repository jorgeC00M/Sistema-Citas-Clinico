package bo.prollajta.citas.plataforma.dominio;

import java.time.Instant;
import java.util.UUID;

/** Búsqueda del superadministrador. Lo nulo no filtra. */
public record Filtro(String texto, Clinica.Estado estado, String plan, String ciudad, String especialidad, boolean conPago,
        Instant antesDe, UUID antesDeId) {}
