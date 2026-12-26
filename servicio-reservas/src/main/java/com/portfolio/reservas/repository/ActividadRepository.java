package com.portfolio.reservas.repository;

import com.portfolio.reservas.entity.Actividad;
import com.portfolio.reservas.entity.TipoActividad;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/**
 * Repositorio para acceder a la tabla "actividades".
 *
 * Al extender JpaRepository<Actividad, Long> ya tenemos, sin escribir nada:
 * save, findById, findAll, deleteById, count...
 * (Actividad = la entidad que gestiona; Long = el tipo de su clave primaria.)
 *
 * Spring Data JPA crea la implementación al arrancar la aplicación, generando
 * la consulta SQL a partir del NOMBRE de cada método.
 */
public interface ActividadRepository extends JpaRepository<Actividad, Long> {

    /**
     * Todas las actividades, ordenadas por tipo y, dentro de cada tipo, por nombre.
     *
     * Spring genera la consulta a partir del nombre del método:
     *   findAll       → todas las actividades
     *   By            → (sin condiciones)
     *   OrderByTipoAsc → ordenadas por tipo, de menor a mayor (alfabéticamente)
     *   NombreAsc     → y después por nombre
     *
     * @EntityGraph(attributePaths = "espacios") → trae también los espacios de cada
     * actividad EN LA MISMA CONSULTA (con un JOIN). Sin esto, como la relación es LAZY,
     * al convertir las actividades a DTO Hibernate lanzaría una consulta extra por
     * cada actividad para buscar sus espacios: 1 + 15 consultas (el "problema N+1").
     * Con @EntityGraph, es 1 sola.
     */
    @EntityGraph(attributePaths = "espacios")
    List<Actividad> findAllByOrderByTipoAscNombreAsc();

    /**
     * Las actividades de un tipo concreto (por ejemplo, solo las CLASES), ordenadas por nombre.
     *
     *   findByTipo       → WHERE tipo = ?
     *   OrderByNombreAsc → ORDER BY nombre
     *
     * También con @EntityGraph, por el mismo motivo.
     */
    @EntityGraph(attributePaths = "espacios")
    List<Actividad> findByTipoOrderByNombreAsc(TipoActividad tipo);
}