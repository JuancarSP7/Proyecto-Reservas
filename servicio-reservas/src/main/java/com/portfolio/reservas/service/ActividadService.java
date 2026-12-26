package com.portfolio.reservas.service;

import com.portfolio.reservas.dto.ActividadResponse;
import com.portfolio.reservas.entity.TipoActividad;

import java.util.List;

/**
 * Operaciones de negocio sobre las actividades del catálogo.
 *
 * Es una INTERFAZ: dice QUÉ se puede hacer, pero no CÓMO.
 * El "cómo" está en ActividadServiceImpl.
 *
 * El controller depende de esta interfaz, no de la implementación. Así, si algún día
 * cambia la forma de obtener las actividades, el controller no se entera.
 */
public interface ActividadService {

    /**
     * Devuelve las actividades del catálogo, con los espacios donde se puede hacer cada una.
     *
     * @param tipo si viene, solo las de ese tipo (CLASE, USO_LIBRE o ALQUILER);
     *             si es null, todas
     * @return las actividades ordenadas por tipo y nombre
     */
    List<ActividadResponse> listarActividades(TipoActividad tipo);
}