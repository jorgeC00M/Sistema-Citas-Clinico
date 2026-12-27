package bo.prollajta.citas.profesionales;

import java.util.UUID;

/** Lo que otros módulos pueden pedir sobre quienes atienden en la clínica activa. */
public interface Profesionales {

    /** Lo mínimo para empezar: su primera sede. */
    void prepararClinica(String ciudad);

    /**
     * Crea un perfil todavía sin usuario.
     *
     * @throws bo.prollajta.citas.compartido.error.ErrorNegocio si el plan no admite más profesionales (USR-12)
     */
    UUID crear(String nombre);

    /** Deja a esa persona con un perfil activo: el que ya tenía o uno nuevo. Respeta el límite del plan. */
    void darPerfil(UUID usuarioId, String nombre);

    /** Si el perfil existe y nadie lo usa para entrar. */
    boolean sinUsuario(UUID profesionalId);

    void vincular(UUID profesionalId, UUID usuarioId);

    boolean esDe(UUID profesionalId, UUID usuarioId);
}
