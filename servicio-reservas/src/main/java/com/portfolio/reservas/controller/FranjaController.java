package com.portfolio.reservas.controller;

import com.portfolio.reservas.config.OpenApiConfig;
import com.portfolio.reservas.dto.FranjaResponse;
import com.portfolio.reservas.service.FranjaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/**
 * Endpoints de consulta de las franjas.
 *
 * Requiere estar autenticado (token JWT), como todos los endpoints del servicio
 * salvo Swagger: lo exige el anyRequest().authenticated() de SecurityConfig.
 */
@RestController
@RequestMapping("/api/franjas")
@Tag(name = "Franjas", description = "Consulta de los huecos de una hora que se pueden reservar")
@SecurityRequirement(name = OpenApiConfig.ESQUEMA_SEGURIDAD)
public class FranjaController {

    private final FranjaService franjaService;

    public FranjaController(FranjaService franjaService) {
        this.franjaService = franjaService;
    }

    /**
     * GET /api/franjas                              → franjas de hoy
     * GET /api/franjas?fecha=2026-12-27             → franjas de ese día
     * GET /api/franjas?fecha=2026-12-27&actividadId=1 → solo las de esa actividad
     *
     * @RequestParam(required = false) → los dos parámetros son opcionales;
     *   si no llegan, valen null y el servicio decide qué hacer.
     *
     * @DateTimeFormat(iso = DATE) → le dice a Spring que la fecha llega con el formato
     *   ISO "año-mes-día" (2026-12-27) y que la convierta en un LocalDate.
     *   Si llega mal (por ejemplo, "27/12/2026"), Spring lanza un
     *   MethodArgumentTypeMismatchException y nuestro ManejadorGlobalExcepciones
     *   responde con un 400 "Parámetro no válido".
     */
    @GetMapping
    @Operation(summary = "Listar las franjas de un día",
            description = "Devuelve las franjas abiertas de un día (hoy por defecto), ordenadas por hora "
                    + "y con sus plazas libres. Se puede filtrar por actividad.")
    public List<FranjaResponse> listarFranjas(
            @Parameter(description = "Día a consultar (formato 2026-12-27). Si no se indica, hoy.")
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha,

            @Parameter(description = "Id de la actividad, para ver solo sus franjas")
            @RequestParam(required = false) Long actividadId) {

        return franjaService.listarFranjas(fecha, actividadId);
    }
}