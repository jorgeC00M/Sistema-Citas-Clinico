package bo.prollajta.citas.identidad.dominio;

import bo.prollajta.citas.compartido.Ids;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import java.util.List;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Lugar de una persona en el equipo de una clínica. */
@Entity
public class Membresia {

    public enum Estado { INVITADO, ACTIVO, SUSPENDIDO }

    @Id
    private UUID id;
    private UUID usuarioId;
    private UUID organizacionId;
    @JdbcTypeCode(SqlTypes.ARRAY)
    @Enumerated(EnumType.STRING)
    private List<Rol> roles;
    @Enumerated(EnumType.STRING)
    private Estado estado;
    private int permisosVersion;

    protected Membresia() {}

    public Membresia(UUID usuarioId, UUID organizacionId, List<Rol> roles) {
        this.id = Ids.nuevo();
        this.usuarioId = usuarioId;
        this.organizacionId = organizacionId;
        this.roles = roles;
        this.estado = Estado.ACTIVO;
        this.permisosVersion = 1;
    }

    /** Los tokens emitidos con los roles anteriores dejan de valer (USR-03). */
    public void cambiarRoles(List<Rol> nuevos) {
        roles = nuevos;
        permisosVersion++;
    }

    public void suspender() {
        estado = Estado.SUSPENDIDO;
        permisosVersion++;
    }

    public void reactivar() {
        estado = Estado.ACTIVO;
        permisosVersion++;
    }

    public UUID id() { return id; }
    public UUID usuarioId() { return usuarioId; }
    public UUID organizacionId() { return organizacionId; }
    public List<Rol> roles() { return roles; }
    public Estado estado() { return estado; }
    public boolean activa() { return estado == Estado.ACTIVO; }
    public boolean activaCon(Rol rol) { return activa() && roles.contains(rol); }
    public int permisosVersion() { return permisosVersion; }
}
