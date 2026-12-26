package com.portfolio.reservas.repository;

import com.portfolio.reservas.entity.HorarioClase;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.DayOfWeek;
import java.util.List;

/**
 * Repositorio del horario semanal de las clases (tabla "horarios_clases").
 */
public interface HorarioClaseRepository extends JpaRepository<HorarioClase, Long> {

    /**
     * Devuelve las clases ACTIVAS de un día de la semana. Por ejemplo, para
     * DayOfWeek.MONDAY, las 9 clases de los lunes.
     *
     * Nombre del método:
     *   findBy          → devuelve las filas que cumplen la condición
     *   DiaSemana       → WHERE dia_semana = ?   (el DiaSemanaConverter traduce
     *                     MONDAY a 1 también en las consultas)
     *   AndActivoTrue   → AND activo = TRUE      (sin parámetro: el valor va en el nombre)
     *
     * @EntityGraph → carga en LA MISMA consulta la actividad y los espacios de cada
     * horario. Sin esto, como las dos relaciones son LAZY, al recorrer los 9 horarios
     * Hibernate haría una consulta más por cada horario para la actividad y otra para
     * los espacios: el problema N+1 que ya resolvimos en ActividadRepository.
     */
    @EntityGraph(attributePaths = {"actividad", "espacios"})
    List<HorarioClase> findByDiaSemanaAndActivoTrue(DayOfWeek diaSemana);
}