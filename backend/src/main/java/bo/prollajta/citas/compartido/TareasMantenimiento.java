package bo.prollajta.citas.compartido;

import com.github.kagkarlsson.scheduler.task.helper.RecurringTask;
import com.github.kagkarlsson.scheduler.task.helper.Tasks;
import com.github.kagkarlsson.scheduler.task.schedule.Schedules;
import java.time.LocalTime;
import java.time.ZoneId;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.simple.JdbcClient;

@Configuration(proxyBeanMethods = false)
class TareasMantenimiento {

    /** Borra lo vencido: claves de idempotencia, enlaces de recuperación y sesiones viejas (ROB-24). */
    @Bean
    RecurringTask<Void> limpiezaDiaria(JdbcClient db) {
        return Tasks.recurring("limpieza-diaria", Schedules.daily(ZoneId.of("America/La_Paz"), LocalTime.of(2, 30)))
                .execute((instancia, contexto) ->
                        db.sql("select limpiar_vencidos()").query((fila, n) -> 1).list());
    }
}
