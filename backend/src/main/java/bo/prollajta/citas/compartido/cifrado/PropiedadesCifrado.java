package bo.prollajta.citas.compartido.cifrado;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param claves llavero con el formato {@code k1:base64,k2:base64}, cada clave de 32 bytes
 * @param activa identificador de la clave con la que se cifra lo nuevo
 */
@ConfigurationProperties("app.cifrado")
record PropiedadesCifrado(String claves, String activa) {
    @Override
    public String toString() {
        return "PropiedadesCifrado[activa=" + activa + "]";
    }
}
