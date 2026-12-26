package com.portfolio.reservas.service.impl;

import com.portfolio.reservas.dto.FranjaResponse;
import com.portfolio.reservas.entity.EstadoFranja;
import com.portfolio.reservas.entity.Franja;
import com.portfolio.reservas.mapper.FranjaMapper;
import com.portfolio.reservas.repository.FranjaRepository;
import com.portfolio.reservas.service.FranjaService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

/**
 * Implementación de la consulta de franjas.
 */
@Service
public class FranjaServiceImpl implements FranjaService {

    // Zona horaria del centro: para saber qué día es "hoy" en España, aunque el
    // servidor esté en otra zona horaria (igual que en TareaGenerarFranjas).
    private static final ZoneId ZONA_HORARIA = ZoneId.of("Europe/Madrid");

    private final FranjaRepository franjaRepository;
    private final FranjaMapper franjaMapper;

    public FranjaServiceImpl(FranjaRepository franjaRepository, FranjaMapper franjaMapper) {
        this.franjaRepository = franjaRepository;
        this.franjaMapper = franjaMapper;
    }

    /**
     * @Transactional(readOnly = true) → igual que en ActividadServiceImpl: solo lee,
     * y así Hibernate se ahorra comprobar si hay cambios que guardar.
     */
    @Override
    @Transactional(readOnly = true)
    public List<FranjaResponse> listarFranjas(LocalDate fecha, Long actividadId) {

        // Si no se indica la fecha, se consulta HOY
        LocalDate dia = (fecha != null) ? fecha : LocalDate.now(ZONA_HORARIA);

        // Principio y final del día, para buscar las franjas que empiezan entre ellos
        LocalDateTime desde = dia.atStartOfDay();   // 00:00
        LocalDateTime hasta = dia.atTime(23, 59);   // 23:59

        // Con actividad → solo las de esa actividad; sin actividad → todas.
        // Solo las ABIERTAS: las canceladas no se pueden reservar, así que no se muestran.
        List<Franja> franjas = (actividadId != null)
                ? franjaRepository.findByActividadIdAndInicioBetweenAndEstadoOrderByInicioAsc(
                actividadId, desde, hasta, EstadoFranja.ABIERTA)
                : franjaRepository.findByInicioBetweenAndEstadoOrderByInicioAscActividadNombreAsc(
                desde, hasta, EstadoFranja.ABIERTA);

        return franjaMapper.aResponse(franjas);
    }
}