package bo.prollajta.citas;

import java.time.Clock;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
@ConfigurationPropertiesScan
public class CitasApplication {

    public static void main(String[] args) {
        if (args.length == 1 && args[0].equals("migrar")) {
            Migracion.ejecutar();
            return;
        }
        SpringApplication.run(CitasApplication.class, args);
    }

    @Bean
    Clock reloj() {
        return Clock.systemUTC();
    }
}
