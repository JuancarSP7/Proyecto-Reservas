package com.portfolio.reservas.dto;

import com.portfolio.reservas.entity.EstadoFranja;
import com.portfolio.reservas.entity.TipoActividad;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Datos de una franja que se devuelven al cliente (GET /api/franjas).
 *
 * Es un DTO: solo lleva lo que el usuario necesita para decidir qué reservar.
 * No incluye, por ejemplo, el campo "version" del bloqueo optimista ni el
 * horario de clase del que salió, que son detalles internos.
 *
 * @param id              id de la franja (el que se usará para reservarla)
 * @param actividadId     id de la actividad
 * @param actividad       nombre de la actividad ("Boxeo", "Natación libre"...)
 * @param tipo            CLASE, USO_LIBRE o ALQUILER
 * @param inicio          fecha y hora de inicio (2026-12-27T10:00)
 * @param fin             fecha y hora de fin (2026-12-27T11:00)
 * @param aforoMaximo     plazas en total
 * @param plazasLibres    plazas que quedan (lo más útil para el usuario)
 * @param precio          precio (null en las clases, incluidas en la cuota)
 * @param estado          ABIERTA o CANCELADA
 * @param espacios        espacios que ocupa (una calle, una pista, una sala...)
 */
public record FranjaResponse(
        Long id,
        Long actividadId,
        String actividad,
        TipoActividad tipo,
        LocalDateTime inicio,
        LocalDateTime fin,
        Integer aforoMaximo,
        Integer plazasLibres,
        BigDecimal precio,
        EstadoFranja estado,
        List<EspacioResponse> espacios
) {
}