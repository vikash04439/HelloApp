package com.learn.rest.HelloApp.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * OpenAPI metadata for the generated Swagger UI. Every operation requires HTTP Basic
 * authentication, matching {@link SecurityConfig}.
 *
 * @author viku.agent
 */
@Configuration
public class OpenApiConfig {

    static final String BASIC_AUTH = "basicAuth";

    @Bean
    public OpenAPI helloAppOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("HelloApp Employee API")
                        .version("v1")
                        .description("""
                                Employee management REST API. Every endpoint returns the standard \
                                `ApiResponse` envelope (`transactionId`, `message`, `data`, `timestamp`, \
                                `statusCode`; list endpoints add `pagination`). \
                                Use the **Authorize** button to supply HTTP Basic credentials."""))
                .components(new Components().addSecuritySchemes(BASIC_AUTH,
                        new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("basic")))
                .addSecurityItem(new SecurityRequirement().addList(BASIC_AUTH));
    }
}
