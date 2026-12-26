package bo.prollajta.citas.compartido.contexto;

import jakarta.persistence.EntityManagerFactory;
import javax.sql.DataSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;

@Configuration(proxyBeanMethods = false)
class ConfiguracionTransacciones {

    @Bean
    PlatformTransactionManager transactionManager(EntityManagerFactory emf, DataSource dataSource) {
        return new GestorTransacciones(emf, dataSource);
    }
}
