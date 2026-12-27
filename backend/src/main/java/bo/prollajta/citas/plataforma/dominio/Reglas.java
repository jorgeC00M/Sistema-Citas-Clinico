package bo.prollajta.citas.plataforma.dominio;

/** Reglas de reserva de una clínica (02 §5). Los límites de cada valor están también en la base. */
public record Reglas(boolean reservaOnlineActiva, int anticipacionMinimaMin, int anticipacionMaximaDias, int intervaloSlotsMin,
        boolean requiereAprobacion, int respuestaSolicitudHoras, int respuestaMinimaAntesHoras, int cancelacionMinimaHoras,
        int maxReprogramaciones, int bloqueoTrasInasistencias, AccionBloqueo accionBloqueo, FormatoHora formatoHora, int trasladoMinimoMin, int version) {

    public enum AccionBloqueo { EXIGIR_ADELANTO, BLOQUEAR_ONLINE }

    public enum FormatoHora { H24, H12 }
}
