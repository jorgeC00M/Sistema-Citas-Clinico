package bo.prollajta.citas.compartido.contexto;

import jakarta.persistence.EntityManagerFactory;
import java.sql.SQLException;
import java.util.UUID;
import javax.sql.DataSource;
import org.springframework.jdbc.datasource.DataSourceUtils;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.transaction.TransactionDefinition;

/**
 * Informa a PostgreSQL la clínica y el usuario al abrir cada transacción (ROB-03). Los valores se borran solos al
 * terminarla, por lo que una conexión devuelta al pool nunca conserva la clínica anterior.
 */
class GestorTransacciones extends JpaTransactionManager {

    GestorTransacciones(EntityManagerFactory emf, DataSource dataSource) {
        super(emf);
        setDataSource(dataSource);
    }

    @Override
    protected void doBegin(Object transaccion, TransactionDefinition definicion) {
        super.doBegin(transaccion, definicion);
        Contexto contexto = ContextoOrganizacion.actual();
        var conexion = DataSourceUtils.getConnection(getDataSource());
        try (var sql = conexion.prepareStatement(
                "select set_config('app.organizacion_id', ?, true), set_config('app.usuario_id', ?, true)")) {
            sql.setString(1, texto(contexto.organizacionId()));
            sql.setString(2, texto(contexto.usuarioId()));
            sql.execute();
        } catch (SQLException e) {
            doCleanupAfterCompletion(transaccion);
            throw new CannotCreateTransactionException("No se pudo fijar la clínica de la transacción", e);
        } finally {
            DataSourceUtils.releaseConnection(conexion, getDataSource());
        }
    }

    private static String texto(UUID id) {
        return id == null ? "" : id.toString();
    }
}
