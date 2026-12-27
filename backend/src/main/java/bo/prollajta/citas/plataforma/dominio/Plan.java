package bo.prollajta.citas.plataforma.dominio;

import java.util.List;

/** Límite nulo = ilimitado. Sin precio anual, solo se vende por mes. */
public record Plan(String codigo, String nombre, int precioMensualCentavos, Integer precioAnualCentavos,
        Integer maxProfesionales, Integer maxSedes, Integer maxCitasMes, Integer maxWhatsappMes, List<String> funciones) {

    /** @return nulo si no se vende por ese periodo */
    public Integer precio(Periodo periodo) {
        return periodo == Periodo.ANUAL ? precioAnualCentavos : Integer.valueOf(precioMensualCentavos);
    }
}
