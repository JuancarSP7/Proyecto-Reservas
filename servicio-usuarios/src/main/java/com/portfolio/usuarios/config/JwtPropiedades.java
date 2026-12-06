package com.portfolio.usuarios.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.nio.charset.StandardCharsets;

/**
 * Propiedades de los tokens JWT, leídas de application.properties:
 *
 *   seguridad.jwt.secreto=${JWT_SECRETO}
 *   seguridad.jwt.expiracion-minutos=60
 *
 * En lugar de leer cada propiedad suelta con @Value, las agrupamos en un record.
 * Spring rellena cada campo con la propiedad que tiene su mismo nombre:
 *   secreto            ← seguridad.jwt.secreto
 *   expiracionMinutos  ← seguridad.jwt.expiracion-minutos
 * (Spring entiende que "expiracion-minutos" y "expiracionMinutos" son lo mismo).
 */

// @ConfigurationProperties → indica a Spring que rellene este record con las
// propiedades que empiezan por "seguridad.jwt".
// Se activa con @EnableConfigurationProperties (está en SecurityConfig).
@ConfigurationProperties(prefix = "seguridad.jwt")
public record JwtPropiedades(String secreto, long expiracionMinutos) {

    /**
     * Constructor "compacto" del record: se ejecuta al crearlo, antes de asignar los campos.
     * Lo usamos para validar la clave AL ARRANCAR la aplicación. Si es demasiado corta,
     * la app no arranca y el mensaje explica por qué (mejor que un error raro más tarde).
     */
    public JwtPropiedades {
        // El algoritmo HS256 exige una clave de al menos 256 bits = 32 bytes
        if (secreto == null || secreto.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException(
                    "La propiedad seguridad.jwt.secreto (JWT_SECRETO) debe tener al menos 32 caracteres. "
                            + "Genera una con: openssl rand -base64 32");
        }
    }
}