package com.portfolio.reservas.repository;

import com.portfolio.reservas.entity.HorarioApertura;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.DayOfWeek;
import java.util.List;

/**
 * Repositorio de los horarios de apertura de las instalaciones (tabla "horarios_apertura").
 */
public interface HorarioAperturaRepository extends JpaRepository<HorarioApertura, Long> {

    /**
     * Devuelve el horario de apertura de un día de la semana: uno por instalación.
     * Ahora solo tenemos el Polideportivo Municipal, así que devolverá una sola fila
     * (por ejemplo, los lunes: de 08:00 a 22:00). Devuelve una lista para que siga
     * funcionando si algún día hay más instalaciones.
     *
     * Si ese día el centro no abre, la lista estará vacía.
     */
    List<HorarioApertura> findByDiaSemana(DayOfWeek diaSemana);
}