package mx.nutrisaas.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    OpenAPI nutrisaasOpenApi() {
        return new OpenAPI().info(new Info()
                .title("NutriSaaS API")
                .description("API REST de la plataforma de gestión nutricional NutriSaaS")
                .version("v1"));
    }
}
