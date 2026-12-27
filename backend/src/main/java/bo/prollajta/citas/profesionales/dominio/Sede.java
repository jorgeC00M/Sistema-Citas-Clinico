package bo.prollajta.citas.profesionales.dominio;

import java.math.BigDecimal;
import java.time.ZoneId;
import java.util.UUID;

public record Sede(UUID id, String nombre, String direccion, String referencia, String ciudad, Departamento departamento,
        BigDecimal latitud, BigDecimal longitud, String telefono, String whatsapp, String zonaHoraria,
        String instruccionesLlegada, boolean activa, int version) {

    public ZoneId zona() {
        return ZoneId.of(zonaHoraria);
    }
}
