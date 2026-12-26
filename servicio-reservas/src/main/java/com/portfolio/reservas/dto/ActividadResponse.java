package com.portfolio.reservas.dto;

import com.portfolio.reservas.entity.TipoActividad;

import java.math.BigDecimal;
import java.util.List;

/**
 * Datos de una actividad que devolvemos en la API, con los espacios donde se puede hacer.
 *
 * Ejemplo en JSON:
 * {
 *   "id": 3,
 *   "nombre": "Pádel",
 *   "descripcion": "Alquiler de una pista de pádel completa...",
 *   "tipo": "ALQUILER",
 *   "aforoMaximo": 1,
 *   "precio": 20.00,
 *   "espacios": [ { "id": 17, "nombre": "Pista de pádel 1", "tipo": "PISTA_PADEL" }, ... ]
 * }
 *
 * ¿Por qué un DTO y no devolver la entidad Actividad directamente?
 *   · Decidimos exactamente qué datos salen en la API (y en qué formato).
 *   · Si cambia la entidad (por ejemplo, una columna nueva interna), la API no cambia.
 *   · Evitamos problemas al convertir a JSON relaciones LAZY o con bucles.
 *
 * "precio" es null en las clases (van incluidas en la cuota).
 */
public record ActividadResponse(
        Long id,
        String nombre,
        String descripcion,
        TipoActividad tipo,
        Integer aforoMaximo,
        BigDecimal precio,
        List<EspacioResponse> espacios
) {
}