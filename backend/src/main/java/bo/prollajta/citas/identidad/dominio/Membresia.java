package bo.prollajta.citas.identidad.dominio;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import java.util.List;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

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

    public UUID organizacionId() { return organizacionId; }
    public List<Rol> roles() { return roles; }
    public boolean activa() { return estado == Estado.ACTIVO; }
    public int permisosVersion() { return permisosVersion; }
}
