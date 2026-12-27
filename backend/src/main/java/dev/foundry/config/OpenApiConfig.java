package dev.foundry.config;

import dev.foundry.dto.response.ErrorResponse;
import dev.foundry.dto.response.FieldErrorDetail;
import io.swagger.v3.core.converter.ModelConverters;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.Schema;
import java.util.Map;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI foundryOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("Foundry API")
                        .version("0.1.0")
                        .description("Foundry REST API specification"));
    }

    @Bean
    public OpenApiCustomizer errorSchemaCustomizer() {
        return openApi -> {
            registerSchema(openApi, ErrorResponse.class);
            registerSchema(openApi, FieldErrorDetail.class);
        };
    }

    @SuppressWarnings("rawtypes")
    private void registerSchema(OpenAPI openApi, Class<?> type) {
        Map<String, Schema> schemas = ModelConverters.getInstance().readAll(type);
        schemas.forEach((name, schema) -> openApi.getComponents().addSchemas(name, schema));
    }
}
