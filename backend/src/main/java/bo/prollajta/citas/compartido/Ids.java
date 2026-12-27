package bo.prollajta.citas.compartido;

import java.security.SecureRandom;
import java.util.UUID;

/** Identificadores UUID v7, ordenados por fecha de creación (01 §2). */
public final class Ids {

    private static final SecureRandom AZAR = new SecureRandom();

    private Ids() {}

    public static UUID nuevo() {
        long alto = (System.currentTimeMillis() << 16) | 0x7000L | (AZAR.nextInt() & 0x0FFFL);
        long bajo = 0x8000000000000000L | (AZAR.nextLong() >>> 2);
        return new UUID(alto, bajo);
    }
}
