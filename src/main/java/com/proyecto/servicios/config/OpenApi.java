package com.proyecto.servicios.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Documentación OpenAPI. No se fija la URL del servidor: Swagger UI usa el mismo origen desde el
 * que se abre, así funciona igual en localhost y en Render. El botón "Authorize" acepta el JWT de
 * POST /auth/login.
 */
@Configuration
public class OpenApi {

    private static final String ESQUEMA_JWT = "bearerAuth";

    @Bean
    public OpenAPI openAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("Servicios Proyecto - Onboarding de clientes")
                        .version("1.0")
                        .description("Registro de clientes personas físicas, cuentas bancarias, usuarios de acceso "
                                + "con JWT y catálogo de productos GestoPago."))
                .components(new Components().addSecuritySchemes(ESQUEMA_JWT, new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList(ESQUEMA_JWT));
    }
}
