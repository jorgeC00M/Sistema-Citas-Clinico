package bo.prollajta.pruebas;

import bo.prollajta.citas.mensajeria.Correos;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

@TestConfiguration(proxyBeanMethods = false)
public class DoblesDePrueba {

    @Bean
    @Primary
    RelojDePrueba relojDePrueba() {
        return new RelojDePrueba();
    }

    @Bean
    @Primary
    CorreosDePrueba correosDePrueba() {
        return new CorreosDePrueba();
    }

    public static final class RelojDePrueba extends Clock {
        private volatile Duration adelanto = Duration.ZERO;

        public void adelantar(Duration tiempo) {
            adelanto = adelanto.plus(tiempo);
        }

        void reiniciar() {
            adelanto = Duration.ZERO;
        }

        @Override public Instant instant() { return Instant.now().plus(adelanto); }
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zona) { return this; }
    }

    public static final class CorreosDePrueba implements Correos {
        private final List<Correo> enviados = new CopyOnWriteArrayList<>();

        @Override public void enviar(Correo correo) { enviados.add(correo); }

        void vaciar() { enviados.clear(); }

        public List<Correo> para(String email) {
            return enviados.stream().filter(c -> c.para().equals(email)).toList();
        }

        /** El envío ocurre en otro hilo. */
        public Correo esperarPara(String email) throws InterruptedException {
            for (int i = 0; i < 100; i++) {
                if (!para(email).isEmpty()) {
                    return para(email).getLast();
                }
                Thread.sleep(50);
            }
            throw new AssertionError("No llegó ningún correo");
        }
    }
}
