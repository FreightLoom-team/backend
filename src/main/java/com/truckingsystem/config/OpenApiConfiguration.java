package com.truckingsystem.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.parameters.Parameter;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfiguration {
    private static final String BEARER_AUTH = "bearerAuth";

    @Bean
    OpenAPI freightLoomOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("FreightLoom API")
                        .version("v1")
                        .description("""
                                Multi-tenant fleet and load management API.
                                Protected endpoints require a Supabase JWT bearer token.
                                Company-scoped endpoints use the signed company_id claim when present;
                                otherwise supply X-Company-Id to select a company the user belongs to.
                                """))
                .components(new Components()
                        .addSecuritySchemes(BEARER_AUTH, new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                                .description("Supabase access token")))
                .addSecurityItem(new SecurityRequirement().addList(BEARER_AUTH));
    }

    @Bean
    OpenApiCustomizer companySelectionHeader() {
        return openApi -> openApi.getPaths().forEach((path, pathItem) -> {
            if (!path.startsWith("/api/v1/")
                    || path.equals("/api/v1/auth/signup")
                    || path.equals("/api/v1/auth/signin")
                    || path.equals("/api/v1/companies")
                    || path.equals("/api/v1/companies/search")
                    || path.equals("/api/v1/company-memberships/join")) {
                return;
            }
            pathItem.readOperations().forEach(operation -> operation.addParametersItem(
                    new Parameter()
                            .name("X-Company-Id")
                            .in("header")
                            .required(false)
                            .description("Optional company selector when the JWT has no company_id claim.")));
        });
    }
}
