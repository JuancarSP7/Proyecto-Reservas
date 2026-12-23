package com.portfolio.usuarios.config;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import com.portfolio.usuarios.security.ManejadorErroresSeguridad;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;

/**
 * Configuración de la seguridad del microservicio:
 *   1. Qué endpoints son públicos (login, registro, documentación de Swagger...)
 *      y cuáles necesitan token o un rol concreto.
 *   2. Cómo se cifran las contraseñas (BCrypt) y cómo se comprueban
 *      las credenciales en el login (AuthenticationManager).
 *   3. Cómo se firman (JwtEncoder) y se comprueban (JwtDecoder) los tokens JWT.
 *   4. Cómo se leen los roles que vienen dentro del token.
 *   5. Qué se responde cuando la seguridad rechaza una petición (401 y 403):
 *      un JSON con ProblemDetail, a través de ManejadorErroresSeguridad.
 */

// @Configuration → clase de configuración: Spring ejecuta sus métodos @Bean al arrancar.
@Configuration

// @EnableWebSecurity → activa nuestra configuración de seguridad web
// (sustituye a la configuración por defecto, que lo bloqueaba todo).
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
     * IMPORTANTE: las reglas se comprueban EN ORDEN, de arriba abajo,
     * y se aplica la PRIMERA que encaja. Por eso las más concretas van primero.
     *
     * Parámetros (los inyecta Spring al arrancar):
     *   http             → el "constructor" de la configuración de seguridad.
     *   manejadorErrores → nuestra clase ManejadorErroresSeguridad (es un @Component),
     *                      que convierte los 401 y 403 de la seguridad en JSON (ProblemDetail).
     */
    // @Bean → el objeto que devuelve el método lo guarda y lo usa Spring.
    @Bean
    public SecurityFilterChain cadenaDeFiltrosDeSeguridad(HttpSecurity http,
                                                          ManejadorErroresSeguridad manejadorErrores) throws Exception {
        http
                // CSRF es una protección pensada para aplicaciones con sesión y cookies
                // (formularios web clásicos). Nuestra API usa tokens en la cabecera
                // Authorization, no cookies, así que no aplica y la desactivamos.
                .csrf(csrf -> csrf.disable())

                // STATELESS → el servidor NO guarda sesiones. Cada petición se identifica
                // solo por su token. Es lo que permite que varios microservicios (o varias
                // copias del mismo) atiendan a un usuario sin compartir memoria.
                .sessionManagement(sesion -> sesion.sessionCreationPolicy(SessionCreationPolicy.STATELESS))

                // Qué puede hacer cada petición, según su ruta y método HTTP
                .authorizeHttpRequests(peticion -> peticion
                        // Página de error interna de Spring Boot: debe ser accesible.
                        // Cuando algo falla (un endpoint que no existe, una excepción...),
                        // Spring Boot redirige internamente la petición a /error para
                        // construir la respuesta. Si /error estuviera protegida, cualquier
                        // error (404, 500...) se "disfrazaría" de 401 sin cuerpo y no
                        // podríamos ver qué ha fallado de verdad.
                        .requestMatchers("/error").permitAll()

                        // Swagger / OpenAPI: documentación pública de la API.
                        //   /swagger-ui.html  → la dirección "bonita", que redirige a la página real.
                        //   /swagger-ui/**    → la página de Swagger UI y sus ficheros (HTML, CSS, JS).
                        //   /v3/api-docs/**   → el JSON con la descripción OpenAPI que lee esa página.
                        // No indicamos método HTTP (GET, POST...), así que la regla vale para todos.
                        // Ver la documentación no da acceso a los datos: para PROBAR los
                        // endpoints protegidos, Swagger seguirá necesitando un token válido,
                        // porque cada prueba pasa por las reglas de abajo como cualquier petición.
                        .requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**").permitAll()

                        // Públicos: registrarse e iniciar sesión (todavía no tienes token)
                        .requestMatchers(HttpMethod.POST, "/api/auth/registro", "/api/auth/login").permitAll()

                        // Cualquier usuario con token puede ver SUS propios datos.
                        // Va ANTES que la regla de {id}, porque "/me" también encajaría con "/{id}".
                        .requestMatchers(HttpMethod.GET, "/api/usuarios/me").authenticated()

                        // Consultar CUALQUIER usuario por su id: solo administradores.
                        // hasRole("ADMIN") busca la autoridad "ROLE_ADMIN" (añade "ROLE_" solo).
                        .requestMatchers(HttpMethod.GET, "/api/usuarios/{id}").hasRole("ADMIN")

                        // Todo lo demás: hace falta un token válido
                        .anyRequest().authenticated())

                // Activa la validación de tokens JWT en la cabecera "Authorization: Bearer <token>".
                .oauth2ResourceServer(oauth2 -> oauth2
                        // Usará el JwtDecoder de abajo para comprobar la firma y la caducidad,
                        // y el conversor de roles para saber qué permisos tiene el usuario.
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(conversorDeRoles()))

                        // 401 → sin token, token falso o caducado.
                        // En lugar de responder con el cuerpo vacío (lo que hacía Spring por
                        // defecto), llama a nuestra clase, que reenvía el error a
                        // ManejadorGlobalExcepciones para responder con un ProblemDetail.
                        // Se configura aquí, dentro de oauth2ResourceServer, porque así se aplica
                        // tanto cuando NO hay token como cuando el token NO es válido.
                        .authenticationEntryPoint(manejadorErrores)

                        // 403 → el token es válido, pero el usuario no tiene el rol necesario
                        // (por ejemplo, Luis pidiendo GET /api/usuarios/{id}). Mismo mecanismo.
                        .accessDeniedHandler(manejadorErrores));

        return http.build();
    }

    // =====================================================================
    //  2. CIFRADO DE CONTRASEÑAS
    // =====================================================================

    /**
     * Cifra las contraseñas con BCrypt (antes estaba en CifradoConfig).
     * Lo usa UsuarioServiceImpl al registrar, y el AuthenticationManager
     * (de abajo) para comprobarlas en el login.
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    // =====================================================================
    //  2b. COMPROBACIÓN DE CREDENCIALES EN EL LOGIN
    // =====================================================================

    /**
     * El AuthenticationManager es el "comprobador de credenciales" de Spring Security.
     * Lo usa nuestro AuthController en el login:
     *
     *   authenticationManager.authenticate(email + contraseña escrita)
     *       → correcto:   devuelve el usuario autenticado, con sus roles
     *       → incorrecto: lanza BadCredentialsException (→ 401)
     *
     * Por dentro usa un DaoAuthenticationProvider, que hace dos cosas:
     *   1. Busca al usuario con nuestro UserDetailsService (UsuarioDetallesService).
     *   2. Compara las contraseñas con el PasswordEncoder (BCrypt).
     *
     * Por seguridad, si el email NO existe también responde "credenciales incorrectas",
     * igual que si la contraseña está mal. Así nadie puede averiguar qué emails
     * están registrados probando en el login.
     *
     * Los parámetros los inyecta Spring:
     *   userDetailsService → nuestro UsuarioDetallesService
     *   passwordEncoder    → el bean BCrypt de esta misma clase
     */
    @Bean
    public AuthenticationManager authenticationManager(UserDetailsService userDetailsService,
                                                       PasswordEncoder passwordEncoder) {
        // "Dao" = Data Access Object: este proveedor comprueba credenciales
        // contra una fuente de datos (la nuestra, a través del UserDetailsService)
        DaoAuthenticationProvider proveedor = new DaoAuthenticationProvider(userDetailsService);
        proveedor.setPasswordEncoder(passwordEncoder);

        // ProviderManager es la implementación estándar de AuthenticationManager
        return new ProviderManager(proveedor);
    }

    // =====================================================================
    //  3. FIRMA Y COMPROBACIÓN DE LOS TOKENS
    // =====================================================================

    /**
     * Convierte el texto de JWT_SECRETO en una clave criptográfica para el algoritmo
     * HMAC-SHA256 (HS256). Es "simétrica": la MISMA clave sirve para firmar y para comprobar.
     */
    private SecretKey crearClaveSecreta(JwtPropiedades propiedades) {
        byte[] bytesDeLaClave = propiedades.secreto().getBytes(StandardCharsets.UTF_8);
        return new SecretKeySpec(bytesDeLaClave, "HmacSHA256");
    }

    /**
     * JwtEncoder → FIRMA los tokens. Lo usa nuestro TokenService en el login.
     * ImmutableSecret → le pasamos la clave secreta a la librería Nimbus, que es la que firma.
     */
    @Bean
    public JwtEncoder jwtEncoder(JwtPropiedades propiedades) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(crearClaveSecreta(propiedades)));
    }

    /**
     * JwtDecoder → COMPRUEBA los tokens que llegan en cada petición:
     *   · que la firma coincide (calculada con la misma clave) → si no, 401
     *   · que no ha caducado (campo "exp" del token) → si no, 401
     * Lo usa automáticamente oauth2ResourceServer() de la cadena de filtros.
     */
    @Bean
    public JwtDecoder jwtDecoder(JwtPropiedades propiedades) {
        return NimbusJwtDecoder.withSecretKey(crearClaveSecreta(propiedades))
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
    }

    // =====================================================================
    //  4. LECTURA DE LOS ROLES DEL TOKEN
    // =====================================================================

    /**
     * Le explica a Spring Security dónde están los roles dentro del token.
     *
     * Nuestros tokens llevan un campo:  "roles": ["ROLE_USER"]
     * Por defecto, Spring los buscaría en un campo llamado "scope" y les añadiría
     * el prefijo "SCOPE_". Aquí le decimos:
     *   · que los lea del campo "roles"
     *   · que NO añada ningún prefijo, porque ya vienen como "ROLE_..."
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