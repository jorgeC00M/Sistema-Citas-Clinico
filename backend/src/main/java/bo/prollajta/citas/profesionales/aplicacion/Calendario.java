package bo.prollajta.citas.profesionales.aplicacion;

import bo.prollajta.citas.compartido.contexto.ContextoOrganizacion;
import bo.prollajta.citas.plataforma.Organizaciones;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import org.springframework.stereotype.Component;

/** Qué día es en la clínica activa. */
@Component
class Calendario {

    private final Organizaciones organizaciones;
    private final Clock reloj;

    Calendario(Organizaciones organizaciones, Clock reloj) {
        this.organizaciones = organizaciones;
        this.reloj = reloj;
    }

    ZoneId zona() {
        return ZoneId.of(organizaciones.buscar(List.of(ContextoOrganizacion.organizacionObligatoria())).getFirst().zonaHoraria());
    }

    Instant ahora() {
        return reloj.instant();
    }

    LocalDate hoy() {
        return LocalDate.ofInstant(ahora(), zona());
    }
}
