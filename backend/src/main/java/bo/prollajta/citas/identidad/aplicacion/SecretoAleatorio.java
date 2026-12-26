package bo.prollajta.citas.identidad.aplicacion;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;

/** Secreto de 256 bits que se entrega una vez. En la base queda solo su hash. */
record SecretoAleatorio(String valor) {

    private static final SecureRandom AZAR = new SecureRandom();

    static SecretoAleatorio nuevo() {
        byte[] bytes = new byte[32];
        AZAR.nextBytes(bytes);
        return new SecretoAleatorio(Base64.getUrlEncoder().withoutPadding().encodeToString(bytes));
    }

    /** Basta SHA-256: el valor ya es aleatorio, a diferencia de una contraseña. */
    byte[] hash() {
        try {
            return MessageDigest.getInstance("SHA-256").digest(valor.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    @Override
    public String toString() {
        return "SecretoAleatorio[oculto]";
    }
}
