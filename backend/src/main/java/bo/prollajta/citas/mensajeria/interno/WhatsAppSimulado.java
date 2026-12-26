package bo.prollajta.citas.mensajeria.interno;

import bo.prollajta.citas.mensajeria.WhatsApp;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** No envía nada. Tampoco escribe el teléfono ni los datos en el log. */
@Component
class WhatsAppSimulado implements WhatsApp {

    private static final Logger log = LoggerFactory.getLogger(WhatsAppSimulado.class);

    @Override
    public String enviarPlantilla(String telefono, String plantilla, List<String> parametros) {
        log.info("WhatsApp simulado: plantilla {}", plantilla);
        return "simulado-" + UUID.randomUUID();
    }
}
