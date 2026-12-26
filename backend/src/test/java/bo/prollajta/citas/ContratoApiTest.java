package bo.prollajta.citas;

import static org.assertj.core.api.Assertions.assertThat;

import bo.prollajta.pruebas.PruebaIntegracion;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * El frontend se genera desde este contrato. Si la API cambia, hay que actualizarlo:
 * {@code ./mvnw test -Dtest=ContratoApiTest -Dcontrato.actualizar} y luego {@code npm run api} en frontend.
 */
class ContratoApiTest extends PruebaIntegracion {

    private static final Path CONTRATO = Path.of("../frontend/openapi.json");

    @Test
    void elContratoGuardadoCoincideConLaApi() throws Exception {
        var json = JsonMapper.builder().enable(SerializationFeature.INDENT_OUTPUT)
                .enable(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS).build();
        var contrato = (ObjectNode) navegador().get("/api/docs").cuerpo();
        contrato.remove("servers");
        String actual = json.writeValueAsString(json.treeToValue(contrato, java.util.TreeMap.class)) + "\n";
        if (System.getProperty("contrato.actualizar") != null) {
            Files.createDirectories(CONTRATO.getParent());
            Files.writeString(CONTRATO, actual);
        }
        assertThat(actual).isEqualTo(Files.readString(CONTRATO));
    }
}
