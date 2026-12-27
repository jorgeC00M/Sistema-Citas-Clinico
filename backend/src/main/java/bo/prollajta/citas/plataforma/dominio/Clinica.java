package bo.prollajta.citas.plataforma.dominio;

import bo.prollajta.citas.plataforma.Organizaciones.Tipo;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

/** Una clínica con todos sus datos administrativos. */
public record Clinica(UUID id, String nombre, String slug, Tipo tipo, Perfil perfil, String especialidad, String ciudad,
        String telefono, String email, String nit, String razonSocial, List<Modulo> modulos, UUID logoId,
        String zonaHoraria, Estado estado, String motivoSuspension, Instant slugCambiadoEn, Instant datosCompletadosEn,
        Instant creadoEn, int version) {

    /** Solo dice si puede operar; el plan está en {@link Suscripcion} (D-42). */
    public enum Estado { ACTIVA, SUSPENDIDA, CANCELADA }

    public enum Perfil {
        MEDICO, ODONTOLOGICO, MIXTO, OTRO;

        public List<Modulo> modulosIniciales() {
            return this == ODONTOLOGICO || this == MIXTO ? List.of(Modulo.ODONTOGRAMA) : List.of();
        }
    }

    /** Partes del sistema que cada clínica puede ocultar (PLT-18). El nombre coincide con la función del plan. */
    public enum Modulo { ODONTOGRAMA }

    public ZoneId zona() {
        return ZoneId.of(zonaHoraria);
    }

    /** Desde cuándo puede volver a cambiar su dirección. Nulo si ya puede. */
    public Instant slugEditableDesde(Instant ahora) {
        Instant desde = slugCambiadoEn == null ? null : slugCambiadoEn.plus(DireccionWeb.ENTRE_CAMBIOS);
        return desde == null || !desde.isAfter(ahora) ? null : desde;
    }
}
