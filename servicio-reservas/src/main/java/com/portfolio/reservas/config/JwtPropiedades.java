package com.portfolio.reservas.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.nio.charset.StandardCharsets;

/**
 * Propiedades de seguridad JWT de este servicio, leídas de application.properties:
 *
 *   seguridad.jwt.secreto = clave para COMPROBAR la firma de los tokens
 *   seguridad.jwt.emisor  = quién debe haber emitido los tokens (claim "iss")
 *
 * Es un record: Spring crea el objeto al arrancar rellenando cada campo con la
 * propiedad del mismo nombre (prefijo "seguridad.jwt"). Así no hay que usar
 * @Value("${...}") en cada sitio, y todas las propiedades del JWT están juntas.
 *
 * A diferencia de servicio-usuarios, aquí no hay "expiracion-minutos": este servicio
 * no crea tokens, solo los comprueba (la caducidad ya viene dentro del token, en "exp").
 */
// @ConfigurationProperties → asocia este record con las propiedades "seguridad.jwt.*".
// Se activa con @EnableConfigurationProperties(JwtPropiedades.class) en SecurityConfig.
@ConfigurationProperties(prefix = "seguridad.jwt")
public record JwtPropiedades(String secreto, String emisor) {

    /**
     * Constructor compacto del record: se ejecuta al crear el objeto, ANTES de
     * guardar los valores. Lo usamos para comprobar que la configuración es correcta
     * y, si no lo es, que la aplicación NO arranque y diga claramente por qué.
     * Es mucho mejor fallar al arrancar que descubrir el problema con la primera petición.
     */
    public JwtPropiedades {
        // HS256 necesita una clave de al menos 256 bits = 32 bytes.
        // Contamos BYTES (no caracteres) porque una letra con tilde ocupa 2 bytes en UTF-8.
        if (secreto == null || secreto.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException(
                    "La propiedad seguridad.jwt.secreto (JWT_SECRETO) debe tener al menos 32 bytes");
        }
        if (emisor == null || emisor.isBlank()) {
            throw new IllegalStateException(
                    "La propiedad seguridad.jwt.emisor es obligatoria");
        }
    }
}