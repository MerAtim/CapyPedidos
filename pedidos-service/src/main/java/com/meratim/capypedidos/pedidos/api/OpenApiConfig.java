package com.meratim.capypedidos.pedidos.api;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class OpenApiConfig {

    /**
     * El servidor es relativo a propósito: desde el Swagger UI del gateway, "Probar" llama al
     * gateway, que es la única puerta de entrada; abierto directo en el servicio, lo llama a él.
     */
    @Bean
    OpenAPI documentacion() {
        return new OpenAPI()
                .info(new Info()
                        .title("Pedidos - CapyPedidos")
                        .version("v1")
                        .description("Pedidos de la tienda. Un pedido nace PENDIENTE y pasa a CONFIRMADO o "
                                + "RECHAZADO cuando el catálogo responde por Kafka si pudo reservar el stock."))
                .addServersItem(new Server().url("/"));
    }
}
