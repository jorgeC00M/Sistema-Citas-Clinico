package bo.prollajta.citas.identidad.aplicacion;

import bo.prollajta.citas.compartido.error.ErrorNegocio;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Semaphore;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.stereotype.Component;

/** Contraseñas con Argon2id (TRV-07). */
@Component
class Contrasenas {

    static final int MINIMO = 10;
    static final int MAXIMO = 128;

    private final Argon2PasswordEncoder argon2 = new Argon2PasswordEncoder(16, 32, 1, 19_456, 2);
    /** Cada cálculo usa 19 MB: sin este tope, muchos logins juntos agotarían la memoria. */
    private final Semaphore turnos = new Semaphore(4);
    private final Set<String> comunes;
    private final String hashDeRelleno;

    Contrasenas() throws IOException {
        comunes = new ClassPathResource("identidad/contrasenas-comunes.txt")
                .getContentAsString(StandardCharsets.UTF_8).lines().collect(Collectors.toUnmodifiableSet());
        hashDeRelleno = argon2.encode("relleno");
    }

    /** Si la cuenta no existe, tarda lo mismo: el tiempo de respuesta no revela qué correos están registrados. */
    boolean coincide(String password, String hash) {
        boolean igual = conTurno(() -> argon2.matches(password, hash == null ? hashDeRelleno : hash));
        return igual && hash != null;
    }

    String codificar(String password) {
        validar(password);
        return conTurno(() -> argon2.encode(password));
    }

    private void validar(String password) {
        if (password.length() < MINIMO || password.length() > MAXIMO) {
            throw invalida("Usa entre " + MINIMO + " y " + MAXIMO + " caracteres.");
        }
        if (comunes.contains(password.toLowerCase(Locale.ROOT))) {
            throw invalida("Esa contraseña es muy común. Elige otra.");
        }
    }

    private static ErrorNegocio invalida(String motivo) {
        return new ErrorNegocio(HttpStatus.BAD_REQUEST, "DATOS_INVALIDOS", "Revisa los datos marcados.", Map.of("password", motivo));
    }

    private <T> T conTurno(Supplier<T> calculo) {
        turnos.acquireUninterruptibly();
        try {
            return calculo.get();
        } finally {
            turnos.release();
        }
    }
}
