package com.portfolio.reservas.repository;

import com.portfolio.reservas.entity.DiaCierre;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;

/**
 * Repositorio de los días de cierre del centro (tabla "dias_cierre").
 *
 * Extiende JpaRepository<DiaCierre, Long>: entidad DiaCierre, con id de tipo Long.
 * Así ya tenemos gratis save(), findById(), findAll(), deleteById()...
 */
public interface DiaCierreRepository extends JpaRepository<DiaCierre, Long> {

    /**
     * ¿Está cerrado el centro en esta fecha?
     *
     * Spring Data genera la consulta a partir del nombre del método:
     *   exists → devuelve true o false (en lugar de cargar la fila entera)
     *   ByFecha → WHERE fecha = ?
     * Es más eficiente que buscar el DiaCierre y comprobar si es null, porque
     * la base de datos solo tiene que decir si existe, sin devolver los datos.
     */
    boolean existsByFecha(LocalDate fecha);
}