package com.meratim.capypedidos.gateway;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPublicKey;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Map;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusReactiveJwtDecoder;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;

/**
 * Hace de Keycloak en los tests: firma tokens con una clave propia, y el gateway los valida con
 * la clave pública, igual que con los de Keycloak. Así se prueban la firma, el vencimiento y el
 * emisor sin levantar Keycloak.
 */
final class TokensDePrueba {

    static final String EMISOR = "http://localhost:8180/realms/capypedidos";

    private static final KeyPair CLAVES = generarClaves();

    private TokensDePrueba() {
    }

    static String de(String usuario, String... roles) {
        return firmar(CLAVES, EMISOR, usuario, Instant.now().plus(Duration.ofMinutes(5)), roles);
    }

    static String vencido(String usuario, String... roles) {
        return firmar(CLAVES, EMISOR, usuario, Instant.now().minus(Duration.ofMinutes(5)), roles);
    }

    /** Un token con la forma correcta pero firmado por otra clave: lo que haría un atacante. */
    static String falsificado(String usuario, String... roles) {
        return firmar(generarClaves(), EMISOR, usuario, Instant.now().plus(Duration.ofMinutes(5)), roles);
    }

    static String deOtroEmisor(String usuario, String... roles) {
        return firmar(CLAVES, "http://otro-servidor/realms/capypedidos", usuario,
                Instant.now().plus(Duration.ofMinutes(5)), roles);
    }

    private static String firmar(KeyPair claves, String emisor, String usuario, Instant vence, String... roles) {
        try {
            var datos = new JWTClaimsSet.Builder()
                    .issuer(emisor)
                    .subject(usuario)
                    .issueTime(Date.from(vence.minus(Duration.ofMinutes(10))))
                    .expirationTime(Date.from(vence))
                    .claim("realm_access", Map.of("roles", List.of(roles)))
                    .build();
            var token = new SignedJWT(new JWSHeader(JWSAlgorithm.RS256), datos);
            token.sign(new RSASSASigner(claves.getPrivate()));
            return token.serialize();
        } catch (Exception e) {
            throw new IllegalStateException("No se pudo firmar el token de prueba", e);
        }
    }

    private static KeyPair generarClaves() {
        try {
            var generador = KeyPairGenerator.getInstance("RSA");
            generador.initialize(2048);
            return generador.generateKeyPair();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    /** Un decodificador como el del gateway, pero con la clave pública de estos tokens. */
    static ReactiveJwtDecoder decodificador() {
        var decodificador = NimbusReactiveJwtDecoder.withPublicKey((RSAPublicKey) CLAVES.getPublic()).build();
        decodificador.setJwtValidator(JwtValidators.createDefaultWithIssuer(EMISOR));
        return decodificador;
    }
}
