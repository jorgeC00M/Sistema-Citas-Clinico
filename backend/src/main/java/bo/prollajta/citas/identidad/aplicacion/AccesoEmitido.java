package bo.prollajta.citas.identidad.aplicacion;

import java.time.Instant;

public record AccesoEmitido(String token, Instant expiraEn) {
    @Override
    public String toString() {
        return "AccesoEmitido[expiraEn=" + expiraEn + "]";
    }
}
