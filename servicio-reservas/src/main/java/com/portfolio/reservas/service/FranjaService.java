package com.portfolio.reservas.service;

import com.portfolio.reservas.dto.FranjaResponse;

import java.time.LocalDate;
import java.util.List;

/**
 * Servicio de consulta de las franjas (los huecos de una hora que se pueden reservar).
 */
public interface FranjaService {

    /**
     * Devuelve las franjas ABIERTAS de un día, ordenadas por hora.
     *
     * @param fecha       día a consultar; si es null, se usa HOY
     * @param actividadId si se indica, solo las franjas de esa actividad;
     *                    si es null, las de todas las actividades
     * @return las franjas (lista vacía si ese día no hay ninguna)
     */
    List<FranjaResponse> listarFranjas(LocalDate fecha, Long actividadId);
}