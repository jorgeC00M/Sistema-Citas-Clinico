package bo.prollajta.citas.plataforma.aplicacion;

import com.github.kagkarlsson.scheduler.task.helper.RecurringTask;
import com.github.kagkarlsson.scheduler.task.helper.Tasks;
import com.github.kagkarlsson.scheduler.task.schedule.Schedules;
import java.time.ZoneId;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class TareasPlataforma {

    /** Cada hora entre las 8 y las 20, para no enviar correos de madrugada. */
    @Bean
    RecurringTask<Void> revisionDeSuscripciones(RevisarSuscripciones revisar) {
        return Tasks.recurring("revisar-suscripciones", Schedules.cron("0 10 8-20 * * *", ZoneId.of("America/La_Paz")))
                .execute((instancia, contexto) -> revisar.ejecutar());
    }
}
