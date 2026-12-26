package bo.prollajta.citas.identidad.aplicacion;

/** Resultado de entrar o renovar. El refresh token viaja solo en la cookie. */
public record SesionAbierta(AccesoEmitido acceso, String refreshToken) {
    @Override
    public String toString() {
        return "SesionAbierta[oculta]";
    }
}
