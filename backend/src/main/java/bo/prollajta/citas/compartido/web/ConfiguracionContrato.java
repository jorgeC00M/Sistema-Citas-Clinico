package bo.prollajta.citas.compartido.web;

import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.Schema;
import java.util.List;
import java.util.Map;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Contrato OpenAPI del que se genera el cliente TypeScript. */
@Configuration(proxyBeanMethods = false)
class ConfiguracionContrato {

    /** Todo campo es obligatorio salvo los marcados con {@code @Schema(nullable = true)}. */
    @Bean
    OpenApiCustomizer camposObligatorios() {
        return api -> {
            api.setInfo(new Info().title("ProLlajta Citas").version("v1"));
            api.getComponents().getSchemas().values().forEach(ConfiguracionContrato::marcar);
        };
    }

    private static void marcar(Schema<?> esquema) {
        if (esquema.getProperties() == null) {
            return;
        }
        List<String> obligatorios = esquema.getProperties().entrySet().stream()
                .filter(p -> !admiteNulo(p.getValue()))
                .map(Map.Entry::getKey).toList();
        esquema.setRequired(obligatorios.isEmpty() ? null : obligatorios);
    }

    private static boolean admiteNulo(Schema<?> campo) {
        return Boolean.TRUE.equals(campo.getNullable()) || (campo.getTypes() != null && campo.getTypes().contains("null"));
    }
}
