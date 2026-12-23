package com.portfolio.usuarios.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Configuración de la documentación OpenAPI (la que muestra Swagger UI).
 *
 * springdoc genera la documentación de los endpoints AUTOMÁTICAMENTE
 * leyendo los controllers. Esta clase solo sirve para completarla con
 * lo que springdoc no puede adivinar por sí solo:
 *
 *   1. Los datos generales de la API: título, descripción, versión, contacto...
 *   2. Cómo se autentica la API: con un token JWT en la cabecera
 *      "Authorization: Bearer <token>". Gracias a esto, Swagger UI muestra
 *      el botón "Authorize", donde se pega el token una sola vez y se envía
 *      después en todas las peticiones protegidas.
 */
@Configuration
public class OpenApiConfig {

    /**
     * Nombre interno del esquema de seguridad.
     *
     * Es solo una "etiqueta": la definimos aquí y la usamos después en los
     * controllers con @SecurityRequirement(name = "bearerAuth") para indicar
     * qué endpoints necesitan el token. Por eso la guardamos en una constante
     * pública: así no hay riesgo de escribirla mal en otro sitio.
     */
    public static final String ESQUEMA_SEGURIDAD = "bearerAuth";

    /**
     * Bean con la descripción general de la API.
     *
     * springdoc busca un bean de tipo OpenAPI al arrancar y "mezcla" su
     * contenido con lo que ha descubierto en los controllers.
     */
    @Bean
    public OpenAPI documentacionApi() {
        return new OpenAPI()
                // ---- Datos generales que aparecen en la cabecera de Swagger UI ----
                .info(new Info()
                        .title("Servicio de usuarios - API de reservas deportivas")
                        .description("""
                                Microservicio encargado del registro, el login y la consulta \
                                de usuarios. Emite los tokens JWT que usan el resto de servicios.

                                Para probar los endpoints protegidos:
                                1. Haz login en POST /api/auth/login y copia el valor de "token".
                                2. Pulsa el botón "Authorize" y pega el token (sin escribir "Bearer").
                                """)
                        .version("v1")
                        .contact(new Contact()
                                .name("JuancarSP7")
                                .url("https://github.com/JuancarSP7/Proyecto-Reservas")))

                // ---- Definición del esquema de seguridad (el botón "Authorize") ----
                .components(new Components()
                        .addSecuritySchemes(ESQUEMA_SEGURIDAD, new SecurityScheme()
                                // HTTP: la autenticación va en una cabecera HTTP estándar.
                                .type(SecurityScheme.Type.HTTP)
                                // "bearer": la cabecera será "Authorization: Bearer <token>".
                                // Swagger añade la palabra "Bearer " por nosotros.
                                .scheme("bearer")
                                // Solo informativo: indica que el token es un JWT.
                                .bearerFormat("JWT")
                                .description("Pega aquí el token obtenido en el login.")));
    }
}