package com.ebr.simulation.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI ebrOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("EBR Simulation API")
                        .version("0.1.0")
                        .description("Portfolio simulation of an MES replacing a paper batch record. "
                                + "Inspired by GMP, ALCOA+, GAMP 5 and 21 CFR Part 11 concepts. "
                                + "This application is not a validated or regulatory-compliant system."))
                .addSecurityItem(new SecurityRequirement().addList("bearerAuth"))
                .components(new Components().addSecuritySchemes(
                        "bearerAuth",
                        new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                ));
    }
}
