package bo.prollajta.citas.mensajeria;

import java.util.List;

/** Hasta M6 solo existe la versión simulada. */
public interface WhatsApp {

    /** @return identificador del mensaje que da el proveedor */
    String enviarPlantilla(String telefono, String plantilla, List<String> parametros);
}
