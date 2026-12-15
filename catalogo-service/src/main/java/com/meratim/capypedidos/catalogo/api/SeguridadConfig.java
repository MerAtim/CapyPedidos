package com.meratim.capypedidos.catalogo.api;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;

/**
 * El catálogo se consulta sin iniciar sesión, pero solo un administrador lo modifica. Valida el
 * token aunque el gateway ya lo haya hecho: si alguien llega al servicio sin pasar por el
 * gateway, igual necesita un token válido (defensa en profundidad).
 */
@Configuration(proxyBeanMethods = false)
class SeguridadConfig {

    @Bean
    SecurityFilterChain seguridad(HttpSecurity http) throws Exception {
        var roles = new JwtAuthenticationConverter();
        roles.setJwtGrantedAuthoritiesConverter(new RolesDeKeycloak());
        return http
                .authorizeHttpRequests(reglas -> reglas
                        .requestMatchers("/actuator/health/**", "/actuator/info", "/v3/api-docs/**",
                                "/swagger-ui/**", "/swagger-ui.html", "/error").permitAll()
                        // Pedidos consulta precios y stock por acá sin token: es información pública.
                        .requestMatchers(HttpMethod.GET, "/api/productos/dados-de-baja").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/productos/**").permitAll()
                        .requestMatchers("/api/productos/**").hasRole("ADMIN")
                        .anyRequest().denyAll())
                .oauth2ResourceServer(servidor -> servidor.jwt(jwt -> jwt.jwtAuthenticationConverter(roles)))
                // Una API con tokens no usa sesión ni cookies, así que no necesita protección CSRF.
                .sessionManagement(sesion -> sesion.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .csrf(csrf -> csrf.disable())
                .build();
    }
}
