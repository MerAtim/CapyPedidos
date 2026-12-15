package com.meratim.capypedidos.gateway;

import io.netty.resolver.DefaultAddressResolverGroup;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.client.reactive.ReactorClientHttpConnector;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusReactiveJwtDecoder;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.ReactiveJwtAuthenticationConverterAdapter;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.netty.http.client.HttpClient;

/**
 * La puerta de entrada valida el token de Keycloak antes de rutear: un request sin permiso se
 * corta acá y no llega a los servicios. El token sigue viaje en el encabezado Authorization, y
 * cada servicio lo vuelve a validar.
 */
@Configuration(proxyBeanMethods = false)
class SeguridadConfig {

    @Bean
    SecurityWebFilterChain seguridad(ServerHttpSecurity http) {
        var roles = new JwtAuthenticationConverter();
        roles.setJwtGrantedAuthoritiesConverter(new RolesDeKeycloak());
        return http
                .authorizeExchange(reglas -> reglas
                        .pathMatchers("/actuator/health/**", "/actuator/info").permitAll()
                        // Swagger UI y la documentación de cada servicio son públicos.
                        .pathMatchers("/swagger-ui.html", "/swagger-ui/**", "/webjars/**", "/v3/api-docs/**",
                                "/docs/**").permitAll()
                        .pathMatchers(HttpMethod.GET, "/api/productos/dados-de-baja").hasRole("ADMIN")
                        .pathMatchers(HttpMethod.GET, "/api/productos/**").permitAll()
                        .pathMatchers("/api/productos/**").hasRole("ADMIN")
                        // Solo un cliente crea pedidos; un administrador los ve y los cancela.
                        .pathMatchers(HttpMethod.POST, "/api/pedidos").hasRole("CLIENTE")
                        .pathMatchers("/api/pedidos/**").hasAnyRole("CLIENTE", "ADMIN")
                        .anyExchange().denyAll())
                .oauth2ResourceServer(servidor -> servidor.jwt(jwt -> jwt
                        .jwtAuthenticationConverter(new ReactiveJwtAuthenticationConverterAdapter(roles))))
                // Una API con tokens no usa sesión ni cookies, así que no necesita protección CSRF.
                .csrf(csrf -> csrf.disable())
                .build();
    }

    /**
     * Verifica la firma con las claves públicas de Keycloak y exige que el token lo haya emitido
     * el realm capypedidos.
     *
     * <p>Reemplaza al de Spring Boot por un detalle de red: el resolvedor DNS de Netty guarda cada
     * dirección según su TTL (en Docker, 10 minutos), así que si Keycloak se reinicia con otra IP,
     * el gateway seguiría buscándolo en la vieja y rechazaría todos los tokens. El resolvedor de
     * Java la vuelve a consultar a los 30 segundos.
     */
    @Bean
    ReactiveJwtDecoder decodificadorDeTokens(
            @Value("${spring.security.oauth2.resourceserver.jwt.jwk-set-uri}") String claves,
            @Value("${spring.security.oauth2.resourceserver.jwt.issuer-uri}") String emisor) {
        var http = HttpClient.create().resolver(DefaultAddressResolverGroup.INSTANCE);
        var decodificador = NimbusReactiveJwtDecoder.withJwkSetUri(claves)
                .webClient(WebClient.builder().clientConnector(new ReactorClientHttpConnector(http)).build())
                .build();
        decodificador.setJwtValidator(JwtValidators.createDefaultWithIssuer(emisor));
        return decodificador;
    }
}
