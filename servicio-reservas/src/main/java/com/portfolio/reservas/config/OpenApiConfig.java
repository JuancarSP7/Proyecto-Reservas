package com.portfolio.reservas.config;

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
 * springdoc genera la documentación de los endpoints AUTOMÁTICAMENTE leyendo los
 * controllers. Esta clase solo la completa con lo que springdoc no puede adivinar:
 *   1. Los datos generales de la API (título, descripción, versión...).
 *   2. Cómo se autentica: con un token JWT en "Authorization: Bearer <token>".
 *      Gracias a esto, Swagger UI muestra el botón "Authorize".
 */
@Configuration
public class OpenApiConfig {

    /**
     * Nombre interno del esquema de seguridad. Se usa en los controllers con
     * @SecurityRequirement(name = OpenApiConfig.ESQUEMA_SEGURIDAD).
     */
    public static final String ESQUEMA_SEGURIDAD = "bearerAuth";

    @Bean
    public OpenAPI documentacionApi() {
        return new OpenAPI()
                // ---- Datos generales que aparecen en la cabecera de Swagger UI ----
                .info(new Info()
                        .title("Servicio de reservas - API de reservas deportivas")
                        .description("""
                                Microservicio encargado del catálogo (actividades y espacios), \
                                las franjas horarias y las reservas.

                                Este servicio NO tiene login: el token lo emite el servicio de usuarios.
                                Para probar los endpoints protegidos:
                                1. Haz login en el servicio de usuarios \
                                (POST http://localhost:8081/api/auth/login) y copia el valor de "token".
                                2. Pulsa el botón "Authorize" y pega el token (sin escribir "Bearer").
                                """)
                        .version("v1")
                        .contact(new Contact()
                                .name("JuancarSP7")
                                .url("https://github.com/JuancarSP7/Proyecto-Reservas")))

                // ---- Definición del esquema de seguridad (el botón "Authorize") ----
                .components(new Components()
                        .addSecuritySchemes(ESQUEMA_SEGURIDAD, new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                                .description("Pega aquí el token obtenido en el login del servicio de usuarios.")));
    }
}