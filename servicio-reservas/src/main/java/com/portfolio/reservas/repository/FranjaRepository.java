package com.portfolio.reservas.repository;

import com.portfolio.reservas.entity.Franja;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;

/**
 * Repositorio de las franjas (tabla "franjas").
 *
 * Al guardar una Franja con save(), también se guardan sus FranjaEspacio,
 * gracias al cascade = ALL de la lista "espacios". Por eso FranjaEspacio
 * no necesita su propio repositorio.
 */
public interface FranjaRepository extends JpaRepository<Franja, Long> {

    /**
     * ¿Hay alguna franja que empiece entre estos dos momentos (ambos incluidos)?
     *
     * Lo usaremos para saber si un día ya tiene franjas, pasando el principio y
     * el final de ese día. Por ejemplo, para el 4 de enero:
     *   desde = 2027-01-04T00:00   hasta = 2027-01-04T23:59
     *
     *   exists          → devuelve true o false
     *   ByInicioBetween → WHERE inicio BETWEEN ? AND ?
     */
    boolean existsByInicioBetween(LocalDateTime desde, LocalDateTime hasta);
}