package bo.prollajta.citas.plataforma.interno;

import bo.prollajta.citas.plataforma.Organizaciones;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
@Transactional(readOnly = true)
class OrganizacionesJdbc implements Organizaciones {

    private final JdbcClient db;

    OrganizacionesJdbc(JdbcClient db) {
        this.db = db;
    }

    @Override
    public List<Resumen> buscar(Collection<UUID> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }
        return db.sql("select id, nombre, slug::text, zona_horaria from organizacion where id in (:ids) order by nombre")
                .param("ids", ids)
                .query((f, n) -> new Resumen(f.getObject(1, UUID.class), f.getString(2), f.getString(3), f.getString(4)))
                .list();
    }
}
