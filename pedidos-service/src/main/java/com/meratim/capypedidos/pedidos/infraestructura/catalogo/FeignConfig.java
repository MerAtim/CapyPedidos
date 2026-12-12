package com.meratim.capypedidos.pedidos.infraestructura.catalogo;

import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@EnableFeignClients(basePackageClasses = CatalogoFeignClient.class)
class FeignConfig {
}
