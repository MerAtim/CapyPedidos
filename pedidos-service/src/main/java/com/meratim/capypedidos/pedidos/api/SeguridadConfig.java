package com.meratim.capypedidos.pedidos.api;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Pedidos valida el token de Keycloak aunque el gateway ya lo haya hecho: si alguien llega al
 * servicio sin pasar por el gateway, igual necesita un token válido (defensa en profundidad).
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
                        // Comprar es cosa de clientes: un administrador gestiona la tienda, no compra con
                        // esa cuenta. Sí ve y cancela los pedidos de todos.
                        .requestMatchers(HttpMethod.POST, "/api/pedidos").hasRole("CLIENTE")
                        .requestMatchers("/api/pedidos/**").hasAnyRole("CLIENTE", "ADMIN")
                        .anyRequest().denyAll())
                .oauth2ResourceServer(servidor -> servidor.jwt(jwt -> jwt.jwtAuthenticationConverter(roles)))
                // Una API con tokens no usa sesión ni cookies, así que no necesita protección CSRF.
                .sessionManagement(sesion -> sesion.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .csrf(csrf -> csrf.disable())
                .build();
    }
}
