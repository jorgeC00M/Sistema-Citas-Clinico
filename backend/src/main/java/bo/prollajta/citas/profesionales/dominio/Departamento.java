package bo.prollajta.citas.profesionales.dominio;

import bo.prollajta.citas.compartido.Textos;
import java.util.Map;

/** Departamentos de Bolivia: deciden qué feriados aplican en una sede. */
public enum Departamento {
    CHUQUISACA, LA_PAZ, COCHABAMBA, ORURO, POTOSI, TARIJA, SANTA_CRUZ, BENI, PANDO;

    private static final Map<String, Departamento> CIUDADES = Map.ofEntries(
            Map.entry("sucre", CHUQUISACA), Map.entry("la paz", LA_PAZ), Map.entry("el alto", LA_PAZ),
            Map.entry("cochabamba", COCHABAMBA), Map.entry("quillacollo", COCHABAMBA), Map.entry("sacaba", COCHABAMBA),
            Map.entry("oruro", ORURO), Map.entry("potosi", POTOSI), Map.entry("tarija", TARIJA),
            Map.entry("santa cruz", SANTA_CRUZ), Map.entry("santa cruz de la sierra", SANTA_CRUZ), Map.entry("montero", SANTA_CRUZ),
            Map.entry("warnes", SANTA_CRUZ), Map.entry("trinidad", BENI), Map.entry("riberalta", BENI), Map.entry("cobija", PANDO));

    /** Nulo si no se reconoce: la clínica lo elige en los datos de la sede. */
    public static Departamento de(String ciudad) {
        return CIUDADES.get(Textos.sinAcentos(ciudad).strip());
    }
}
