package bo.prollajta.citas.compartido.web;

import bo.prollajta.citas.compartido.error.ErrorNegocio;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import io.github.bucket4j.Bucket;
import java.time.Duration;
import org.springframework.stereotype.Component;

/** Límites de peticiones en memoria (TRV-08). Suficiente mientras haya una sola instancia de la API. */
@Component
public class Limites {

    private final Cache<String, Bucket> cubos =
            Caffeine.newBuilder().maximumSize(100_000).expireAfterAccess(Duration.ofHours(2)).build();

    /** Gasta un intento, o lanza 429 si ya no quedan. */
    public void gastar(String operacion, String clave, int maximo, Duration periodo) {
        if (!intentar(operacion, clave, maximo, periodo)) {
            throw ErrorNegocio.demasiadosIntentos();
        }
    }

    public boolean intentar(String operacion, String clave, int maximo, Duration periodo) {
        return cubos.get(operacion + ':' + clave, k -> Bucket.builder()
                        .addLimit(l -> l.capacity(maximo).refillGreedy(maximo, periodo))
                        .build())
                .tryConsume(1);
    }
}
