package com.portfolio.reservas.mapper;

import com.portfolio.reservas.dto.EspacioResponse;
import com.portfolio.reservas.dto.FranjaResponse;
import com.portfolio.reservas.entity.Espacio;
import com.portfolio.reservas.entity.Franja;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;

/**
 * Convierte las entidades Franja en el DTO FranjaResponse que se devuelve al cliente.
 *
 * @Component → Spring crea un objeto de esta clase para poder inyectarlo en el servicio.
 */
@Component
public class FranjaMapper {

    /**
     * Convierte una franja en su DTO.
     */
    public FranjaResponse aResponse(Franja franja) {
        // La franja tiene una lista de FranjaEspacio (la tabla intermedia); de cada uno
        // sacamos su Espacio, lo ordenamos por id (calle 7 antes que calle 8) y lo
        // convertimos en EspacioResponse.
        List<EspacioResponse> espacios = franja.getEspacios().stream()
                .map(franjaEspacio -> franjaEspacio.getEspacio())
                .sorted(Comparator.comparing(Espacio::getId))
                .map(espacio -> new EspacioResponse(espacio.getId(), espacio.getNombre(), espacio.getTipo()))
                .toList();

        return new FranjaResponse(
                franja.getId(),
                franja.getActividad().getId(),
                franja.getActividad().getNombre(),
                franja.getActividad().getTipo(),
                franja.getInicio(),
                franja.getFin(),
                franja.getAforoMaximo(),
                franja.getPlazasLibres(),   // método de ayuda de Franja: aforo - ocupadas
                franja.getPrecio(),
                franja.getEstado(),
                espacios
        );
    }

    /**
     * Convierte una lista de franjas, manteniendo el orden en que llegan
     * (el repositorio ya las devuelve ordenadas por hora).
     */
    public List<FranjaResponse> aResponse(List<Franja> franjas) {
        return franjas.stream()
                .map(this::aResponse)
                .toList();
    }
}