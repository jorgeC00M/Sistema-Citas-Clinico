package bo.prollajta.citas.identidad.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

@Entity
public class Usuario {

    public static final int MAX_INTENTOS = 5;
    public static final Duration BLOQUEO = Duration.ofMinutes(15);

    public enum Estado { ACTIVO, INACTIVO }

    @Id
    private UUID id;

    @Column(columnDefinition = "citext", updatable = false)
    private String email;

    private String telefono;
    private String nombre;
    private String apellido;
    private String passwordHash;
    private Instant emailVerificadoEn;
    private Instant ultimoAccesoEn;
    private int intentosFallidos;
    private Instant intentosDesde;
    private Instant bloqueadoHasta;

    @Enumerated(EnumType.STRING)
    private Estado estado;

    /** El sistema no puede cambiarlo: la base no le da permiso. */
    @Column(insertable = false, updatable = false)
    private boolean superadmin;

    protected Usuario() {}

    public Usuario(UUID id, String email, String nombre, String apellido, String telefono, String passwordHash) {
        this.id = id;
        this.email = email;
        this.nombre = nombre;
        this.apellido = apellido;
        this.telefono = telefono;
        this.passwordHash = passwordHash;
        this.estado = Estado.ACTIVO;
    }

    /** La cuenta existía, pero su correo nunca se confirmó: pasa a quien sí lo demostró. */
    public void tomarPosesion(String nombre, String apellido, String hash) {
        this.nombre = nombre;
        this.apellido = apellido;
        this.telefono = null;
        cambiarPassword(hash);
    }

    /** Abrió un enlace que solo llegó a su correo. */
    public void verificarEmail(Instant ahora) {
        if (emailVerificadoEn == null) {
            emailVerificadoEn = ahora;
        }
    }

    public boolean puedeEntrar(Instant ahora) {
        return estado == Estado.ACTIVO && (bloqueadoHasta == null || !bloqueadoHasta.isAfter(ahora));
    }

    /** @return verdadero si este fallo bloqueó la cuenta */
    public boolean registrarFallo(Instant ahora) {
        if (intentosDesde == null || intentosDesde.plus(BLOQUEO).isBefore(ahora)) {
            intentosDesde = ahora;
            intentosFallidos = 0;
        }
        intentosFallidos++;
        if (intentosFallidos < MAX_INTENTOS) {
            return false;
        }
        bloqueadoHasta = ahora.plus(BLOQUEO);
        olvidarFallos();
        return true;
    }

    public void registrarAcceso(Instant ahora) {
        ultimoAccesoEn = ahora;
        bloqueadoHasta = null;
        olvidarFallos();
    }

    public void cambiarPassword(String hash) {
        passwordHash = hash;
        bloqueadoHasta = null;
        olvidarFallos();
    }

    private void olvidarFallos() {
        intentosFallidos = 0;
        intentosDesde = null;
    }

    public UUID id() { return id; }
    public String email() { return email; }
    public String nombre() { return nombre; }
    public String apellido() { return apellido; }
    public String passwordHash() { return passwordHash; }
    public boolean emailVerificado() { return emailVerificadoEn != null; }
    public boolean superadmin() { return superadmin; }
    public boolean activo() { return estado == Estado.ACTIVO; }
}
