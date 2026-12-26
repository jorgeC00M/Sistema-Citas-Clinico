package bo.prollajta.citas.identidad.aplicacion;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param jwtSecreto al menos 32 bytes
 * @param cookieSegura falso solo en desarrollo, para probar sin HTTPS
 */
@ConfigurationProperties("app.acceso")
public record PropiedadesAcceso(String jwtSecreto, boolean cookieSegura) {
    @Override
    public String toString() {
        return "PropiedadesAcceso[cookieSegura=" + cookieSegura + "]";
    }
}
