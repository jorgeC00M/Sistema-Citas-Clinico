package bo.prollajta.citas.compartido.web;

import bo.prollajta.citas.compartido.error.ErrorNegocio;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;

/** Punto donde sigue una lista ordenada de lo más nuevo a lo más viejo (01 §3). */
public record Cursor(Instant creadoEn, UUID id) {

    public String texto() {
        return Base64.getUrlEncoder().withoutPadding().encodeToString((creadoEn + "|" + id).getBytes(StandardCharsets.UTF_8));
    }

    /** @param texto nulo para empezar desde lo más reciente */
    public static Cursor de(String texto) {
        if (texto == null) {
            return new Cursor(null, null);
        }
        try {
            String[] partes = new String(Base64.getUrlDecoder().decode(texto), StandardCharsets.UTF_8).split("\\|");
            return new Cursor(Instant.parse(partes[0]), UUID.fromString(partes[1]));
        } catch (RuntimeException e) {
            throw ErrorNegocio.campo("cursor", "La página pedida no existe.");
        }
    }
}
