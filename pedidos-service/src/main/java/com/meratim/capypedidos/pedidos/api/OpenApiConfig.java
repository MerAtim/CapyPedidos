package com.meratim.capypedidos.pedidos.api;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.OAuthFlow;
import io.swagger.v3.oas.models.security.OAuthFlows;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class OpenApiConfig {

    /** El esquema de seguridad que usan los endpoints protegidos. */
    static final String KEYCLOAK = "keycloak";

    /**
     * El servidor es relativo a propósito: desde el Swagger UI del gateway, "Probar" llama al
     * gateway, que es la única puerta de entrada; abierto directo en el servicio, lo llama a él.
     *
     * <p>El botón "Authorize" inicia sesión en Keycloak con el flujo authorization code y PKCE:
     * el navegador va al login de Keycloak, que es quien emite los tokens que el servicio valida.
     */
    @Bean
    OpenAPI documentacion(@Value("${spring.security.oauth2.resourceserver.jwt.issuer-uri}") String realm) {
        return new OpenAPI()
                .info(new Info()
                        .title("Pedidos - CapyPedidos")
                        .version("v1")
                        .description("Pedidos de la tienda. Un pedido nace PENDIENTE y pasa a CONFIRMADO o "
                                + "RECHAZADO cuando el catálogo responde por Kafka si pudo reservar el stock."))
                .addServersItem(new Server().url("/"))
                .components(new Components().addSecuritySchemes(KEYCLOAK, new SecurityScheme()
                        .type(SecurityScheme.Type.OAUTH2)
                        .description("Iniciá sesión con un usuario de Keycloak")
                        .flows(new OAuthFlows().authorizationCode(new OAuthFlow()
                                .authorizationUrl(realm + "/protocol/openid-connect/auth")
                                .tokenUrl(realm + "/protocol/openid-connect/token")))));
    }
}
