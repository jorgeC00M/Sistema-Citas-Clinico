package bo.prollajta.citas.compartido.contexto;

import java.util.UUID;

/** Clínica activa y usuario de la operación en curso. Cualquiera de los dos puede faltar. */
public record Contexto(UUID organizacionId, UUID usuarioId) {

    static final Contexto VACIO = new Contexto(null, null);

    public static Contexto de(UUID organizacionId, UUID usuarioId) {
        return new Contexto(organizacionId, usuarioId);
    }

    /** Sin clínica: solo sirve para entrar al sistema y elegirla. */
    public static Contexto soloUsuario(UUID usuarioId) {
        return new Contexto(null, usuarioId);
    }
}
