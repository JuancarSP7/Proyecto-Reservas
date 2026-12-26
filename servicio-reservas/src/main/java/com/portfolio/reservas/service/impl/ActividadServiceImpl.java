package com.portfolio.reservas.service.impl;

import com.portfolio.reservas.dto.ActividadResponse;
import com.portfolio.reservas.entity.Actividad;
import com.portfolio.reservas.entity.TipoActividad;
import com.portfolio.reservas.mapper.ActividadMapper;
import com.portfolio.reservas.repository.ActividadRepository;
import com.portfolio.reservas.service.ActividadService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Implementación de ActividadService: aquí está el CÓMO de cada operación.
 *
 * Flujo: controller → service (interfaz) → ESTA CLASE → repository → base de datos
 */
// @Service → componente de lógica de negocio. Spring crea un objeto de esta clase
// y lo inyecta en quien pida un ActividadService (la interfaz).
@Service

// @RequiredArgsConstructor (Lombok) → genera el constructor con los campos "final".
// Spring lo usa para inyectar las dependencias (no hace falta @Autowired).
@RequiredArgsConstructor
public class ActividadServiceImpl implements ActividadService {

    // Dependencias que Spring nos pasa por el constructor
    private final ActividadRepository actividadRepository;
    private final ActividadMapper actividadMapper;

    /**
     * @Transactional(readOnly = true) → toda la operación se hace dentro de una
     * transacción de SOLO LECTURA: la base de datos puede optimizarla, y Hibernate
     * no revisa si hay cambios que guardar.
     */
    @Override
    @Transactional(readOnly = true)
    public List<ActividadResponse> listarActividades(TipoActividad tipo) {

        // Si no se indica tipo, todas; si se indica, solo las de ese tipo.
        // Las dos consultas traen ya los espacios (gracias al @EntityGraph del repositorio).
        List<Actividad> actividades = (tipo == null)
                ? actividadRepository.findAllByOrderByTipoAscNombreAsc()
                : actividadRepository.findByTipoOrderByNombreAsc(tipo);

        // Convertimos cada entidad en un DTO:
        //   stream()                    → recorre las actividades una a una
        //   map(actividadMapper::aResponse) → convierte cada Actividad en un ActividadResponse
        //   toList()                    → lo junta todo en una lista
        return actividades.stream()
                .map(actividadMapper::aResponse)
                .toList();
    }
}