package com.portfolio.reservas.controller;

import com.portfolio.reservas.config.OpenApiConfig;
import com.portfolio.reservas.dto.ActividadResponse;
import com.portfolio.reservas.entity.TipoActividad;
import com.portfolio.reservas.service.ActividadService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Endpoints del catálogo de actividades.
 *
 * El controller es la "puerta de entrada" del microservicio:
 *   1. Recibe la petición HTTP.
 *   2. Llama al service, que es quien aplica las reglas de negocio.
 *   3. Devuelve la respuesta con el código HTTP adecuado.
 * No contiene lógica de negocio ni accede a la base de datos.
 *
 * Documentación (Swagger): @Tag y @SecurityRequirement no cambian cómo funciona
 * el controller; solo le dan información a springdoc para la página de Swagger UI.
 */
// @Tag (Swagger) → agrupa estos endpoints en Swagger UI bajo "Actividades"
@Tag(name = "Actividades", description = "Catálogo de actividades del centro (requiere token)")

// @SecurityRequirement (Swagger) → indica que estos endpoints necesitan el token.
// Quien los protege de verdad es SecurityConfig (anyRequest().authenticated()).
@SecurityRequirement(name = OpenApiConfig.ESQUEMA_SEGURIDAD)

// @RestController → atiende peticiones HTTP y convierte lo que devuelve a JSON
@RestController

// @RequestMapping → todos los endpoints de esta clase empiezan por /api/actividades
@RequestMapping("/api/actividades")

// @RequiredArgsConstructor (Lombok) → constructor para inyectar el service
@RequiredArgsConstructor
public class ActividadController {

    // Dependemos de la INTERFAZ; Spring inyecta ActividadServiceImpl
    private final ActividadService actividadService;

    /**
     * Devuelve el catálogo de actividades, con los espacios donde se puede hacer cada una.
     *
     * GET http://localhost:8082/api/actividades            → todas
     * GET http://localhost:8082/api/actividades?tipo=CLASE → solo las clases
     *
     * Acceso: cualquier usuario con un token válido.
     *
     * Respuestas:
     *   200 OK           → la lista de actividades
     *   400 Bad Request  → el tipo indicado no existe (por ejemplo, ?tipo=NATACION)
     *   401 Unauthorized → sin token, o token falso o caducado
     */
    @GetMapping
    public ResponseEntity<List<ActividadResponse>> listarActividades(

            // @RequestParam → toma el valor de un parámetro de la URL: ?tipo=CLASE
            //   required = false → es opcional; si no viene, tipo es null
            // Spring convierte solo el texto "CLASE" en el enum TipoActividad.CLASE.
            // Si el texto no es ningún valor del enum, lanza MethodArgumentTypeMismatchException,
            // que convertimos en un 400 en ManejadorGlobalExcepciones.
            @RequestParam(required = false) TipoActividad tipo) {

        return ResponseEntity.ok(actividadService.listarActividades(tipo));
    }
}