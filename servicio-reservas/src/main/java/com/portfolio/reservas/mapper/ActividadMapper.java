package com.portfolio.reservas.mapper;

import com.portfolio.reservas.dto.ActividadResponse;
import com.portfolio.reservas.dto.EspacioResponse;
import com.portfolio.reservas.entity.Actividad;
import com.portfolio.reservas.entity.Espacio;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;

/**
 * Convierte las entidades del catálogo en los DTOs que devuelve la API.
 *
 * Tener la conversión en una clase aparte cumple el principio de "una responsabilidad
 * por clase": el DTO solo transporta datos, el service solo aplica reglas de negocio
 * y el mapper solo convierte.
 */
// @Component → Spring crea un único objeto de esta clase y lo inyecta donde se necesite.
@Component
public class ActividadMapper {

    /**
     * Convierte una entidad Actividad (con sus espacios) en un ActividadResponse.
     *
     * IMPORTANTE: los espacios tienen que venir ya cargados (con el @EntityGraph del
     * repositorio). Si no, al recorrerlos fuera de una transacción daría el error
     * LazyInitializationException, porque tenemos spring.jpa.open-in-view=false.
     */
    public ActividadResponse aResponse(Actividad actividad) {

        // De Set<Espacio> a List<EspacioResponse>, ordenados por id:
        //   stream()                → recorre los espacios uno a uno
        //   sorted(...)             → los ordena por id. Un Set NO tiene orden, así que
        //                             sin esto las calles podrían salir desordenadas
        //                             (Calle 5, Calle 2, Calle 7...)
        //   map(this::aResponse)    → convierte cada Espacio en un EspacioResponse
        //                             (usa el método de abajo)
        //   toList()                → lo junta todo en una lista
        List<EspacioResponse> espacios = actividad.getEspacios().stream()
                .sorted(Comparator.comparing(Espacio::getId))
                .map(this::aResponse)
                .toList();

        return new ActividadResponse(
                actividad.getId(),
                actividad.getNombre(),
                actividad.getDescripcion(),
                actividad.getTipo(),
                actividad.getAforoMaximo(),
                actividad.getPrecio(),
                espacios
        );
    }

    /**
     * Convierte una entidad Espacio en un EspacioResponse.
     * Es público porque lo reutilizaremos cuando devolvamos espacios en otros endpoints.
     */
    public EspacioResponse aResponse(Espacio espacio) {
        return new EspacioResponse(
                espacio.getId(),
                espacio.getNombre(),
                espacio.getTipo()
        );
    }
}