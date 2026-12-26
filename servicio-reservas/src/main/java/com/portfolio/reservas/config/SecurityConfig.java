package com.portfolio.reservas.config;

import com.portfolio.reservas.security.ManejadorErroresSeguridad;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;

/**
 * Configuración de la seguridad de servicio-reservas.
 *
 * Este servicio es un "Resource Server" (servidor de recursos): protege sus datos
 * (actividades, franjas, reservas) y solo los entrega a quien trae un token válido.
 *
 * NO tiene login ni contraseñas: los tokens los emite servicio-usuarios.
 * Aquí solo los COMPROBAMOS:
 *   1. Que la firma es correcta (se calculó con la misma clave JWT_SECRETO).
 *   2. Que no han caducado (claim "exp").
 *   3. Que los ha emitido servicio-usuarios (claim "iss").
 * Después leemos los roles que vienen dentro para decidir qué puede hacer cada uno.
 *   4. Si la seguridad rechaza una petición (401 o 403), se responde con un JSON
 *      ProblemDetail, a través de ManejadorErroresSeguridad.
 *
 * Por eso esta clase es mucho más corta que la de servicio-usuarios: no hay
 * PasswordEncoder, ni AuthenticationManager, ni JwtEncoder.
 */
// @Configuration → clase de configuración: Spring ejecuta sus métodos @Bean al arrancar.
@Configuration

// @EnableWebSecurity → activa nuestra configuración de seguridad web
// (sustituye a la configuración por defecto, que lo bloqueaba todo con un formulario de login).
@EnableWebSecurity

// @EnableConfigurationProperties → activa el record JwtPropiedades para que Spring
// lo rellene con las propiedades "seguridad.jwt.*" y lo pueda inyectar.
@EnableConfigurationProperties(JwtPropiedades.class)
public class SecurityConfig {

    // =====================================================================
    //  1. REGLAS DE ACCESO
    // =====================================================================

    /**
     * La "cadena de filtros" de seguridad: por aquí pasa CADA petición HTTP
     * antes de llegar a un controller.
     *
     * Las reglas se comprueban EN ORDEN, de arriba abajo, y se aplica la PRIMERA que encaja.
     *
     * De momento solo hay reglas generales. Cuando creemos los endpoints de reservas,
     * monitores y administración, añadiremos aquí las reglas por rol
     * (hasRole("MONITOR"), hasRole("ADMIN")...).
     *
     * Parámetros (los inyecta Spring al arrancar):
     *   http             → el "constructor" de la configuración de seguridad.
     *   manejadorErrores → nuestra clase ManejadorErroresSeguridad (es un @Component),
     *                      que convierte los 401 y 403 de la seguridad en JSON (ProblemDetail).
     */
    @Bean
    public SecurityFilterChain cadenaDeFiltrosDeSeguridad(HttpSecurity http,
                                                          ManejadorErroresSeguridad manejadorErrores) throws Exception {
        http
                // CSRF es una protección pensada para aplicaciones con sesión y cookies.
                // Nuestra API usa tokens en la cabecera Authorization, así que no aplica.
                .csrf(csrf -> csrf.disable())

                // STATELESS → el servidor NO guarda sesiones: cada petición se identifica
                // solo por su token. Así cualquier copia de este servicio puede atenderla.
                .sessionManagement(sesion -> sesion.sessionCreationPolicy(SessionCreationPolicy.STATELESS))

                .authorizeHttpRequests(peticion -> peticion
                        // Página de error interna de Spring Boot: debe ser accesible para que
                        // los errores (404, 500...) no se "disfracen" de 401 sin cuerpo.
                        .requestMatchers("/error").permitAll()

                        // Swagger / OpenAPI: documentación pública de la API.
                        // Ver la documentación no da acceso a los datos: para PROBAR los
                        // endpoints protegidos seguirá haciendo falta un token válido.
                        .requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**").permitAll()

                        // Todo lo demás: hace falta un token válido de servicio-usuarios
                        .anyRequest().authenticated())

                // Activa la validación de tokens JWT en la cabecera "Authorization: Bearer <token>".
                .oauth2ResourceServer(oauth2 -> oauth2
                        // Usará el JwtDecoder de abajo para comprobar el token, y el conversor
                        // de roles para saber qué permisos tiene el usuario.
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(conversorDeRoles()))

                        // 401 → sin token, token falso, caducado o de otro emisor.
                        // En lugar de responder con el cuerpo vacío (lo que hace Spring por
                        // defecto), llama a nuestra clase, que reenvía el error a
                        // ManejadorGlobalExcepciones para responder con un ProblemDetail.
                        // Se configura aquí, dentro de oauth2ResourceServer, porque así se aplica
                        // tanto cuando NO hay token como cuando el token NO es válido.
                        .authenticationEntryPoint(manejadorErrores)

                        // 403 → el token es válido, pero el usuario no tiene el rol necesario.
                        // Mismo mecanismo.
                        .accessDeniedHandler(manejadorErrores));

        return http.build();
    }

    // =====================================================================
    //  2. COMPROBACIÓN DE LOS TOKENS
    // =====================================================================

    /**
     * JwtDecoder → COMPRUEBA los tokens que llegan en cada petición.
     * Lo usa automáticamente oauth2ResourceServer() de la cadena de filtros.
     *
     * Si el token no supera alguna comprobación, la petición se rechaza con un 401.
     */
    @Bean
    public JwtDecoder jwtDecoder(JwtPropiedades propiedades) {
        // Convierte el texto de JWT_SECRETO en una clave para el algoritmo HMAC-SHA256 (HS256).
        // Es la MISMA clave con la que servicio-usuarios firma los tokens: con HS256,
        // la misma clave sirve para firmar y para comprobar (clave "simétrica").
        byte[] bytesDeLaClave = propiedades.secreto().getBytes(StandardCharsets.UTF_8);
        SecretKey clave = new SecretKeySpec(bytesDeLaClave, "HmacSHA256");

        // 1. Comprobación de la FIRMA: solo se aceptan tokens firmados con HS256 y esta clave.
        NimbusJwtDecoder decodificador = NimbusJwtDecoder.withSecretKey(clave)
                .macAlgorithm(MacAlgorithm.HS256)
                .build();

        // 2. Comprobación del CONTENIDO del token:
        //    createDefaultWithIssuer(...) incluye las comprobaciones por defecto
        //    (que no haya caducado: claim "exp") y AÑADE una más:
        //    que el emisor (claim "iss") sea "servicio-usuarios".
        //    Así, aunque alguien consiguiera un token firmado con la misma clave
        //    pero emitido por otro sistema, aquí no serviría.
        decodificador.setJwtValidator(JwtValidators.createDefaultWithIssuer(propiedades.emisor()));

        return decodificador;
    }

    // =====================================================================
    //  3. LECTURA DE LOS ROLES DEL TOKEN
    // =====================================================================

    /**
     * Le explica a Spring Security dónde están los roles dentro del token.
     * Es IGUAL que en servicio-usuarios, porque los tokens son los mismos.
     *
     * Los tokens llevan un campo:  "roles": ["ROLE_USER", "ROLE_ADMIN"]
     * Por defecto, Spring los buscaría en un campo llamado "scope" y les añadiría
     * el prefijo "SCOPE_". Aquí le decimos:
     *   · que los lea del campo "roles"
     *   · que NO añada ningún prefijo, porque ya vienen como "ROLE_..."
     * Gracias a esto, más adelante podremos usar hasRole("ADMIN") o hasRole("MONITOR").
     */
    private JwtAuthenticationConverter conversorDeRoles() {
        JwtGrantedAuthoritiesConverter lectorDeRoles = new JwtGrantedAuthoritiesConverter();
        lectorDeRoles.setAuthoritiesClaimName("roles");
        lectorDeRoles.setAuthorityPrefix("");

        JwtAuthenticationConverter conversor = new JwtAuthenticationConverter();
        conversor.setJwtGrantedAuthoritiesConverter(lectorDeRoles);
        return conversor;
    }
}