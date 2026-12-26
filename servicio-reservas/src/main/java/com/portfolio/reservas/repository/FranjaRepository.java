package com.portfolio.reservas.repository;

import com.portfolio.reservas.entity.EstadoFranja;
import com.portfolio.reservas.entity.Franja;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;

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
     * Lo usa el generador para saber si un día ya tiene franjas, pasando el principio
     * y el final de ese día. Por ejemplo, para el 4 de enero:
     *   desde = 2027-01-04T00:00   hasta = 2027-01-04T23:59
     *
     *   exists          → devuelve true o false
     *   ByInicioBetween → WHERE inicio BETWEEN ? AND ?
     */
    boolean existsByInicioBetween(LocalDateTime desde, LocalDateTime hasta);

    /**
     * Franjas de un día con un estado (normalmente ABIERTA), ordenadas por hora y,
     * dentro de la misma hora, por el nombre de la actividad.
     *
     * Nombre del método:
     *   findBy
     *   InicioBetween           → WHERE inicio BETWEEN ? AND ?
     *   AndEstado               → AND estado = ?
     *   OrderByInicioAsc        → ORDER BY inicio
     *   ActividadNombreAsc      → , actividad.nombre   (Spring Data sigue la relación
     *                             "actividad" de Franja y ordena por su "nombre")
     *
     * @EntityGraph → carga en LA MISMA consulta, junto a cada franja:
     *   "actividad"         → su actividad (para el nombre, el tipo...)
     *   "espacios"          → su lista de FranjaEspacio
     *   "espacios.espacio"  → y, dentro de cada FranjaEspacio, el Espacio (para el nombre)
     * Sin esto, con más de 200 franjas al día, Hibernate haría cientos de consultas
     * extra (problema N+1). El punto en "espacios.espacio" indica una relación anidada.
     */
    @EntityGraph(attributePaths = {"actividad", "espacios", "espacios.espacio"})
    List<Franja> findByInicioBetweenAndEstadoOrderByInicioAscActividadNombreAsc(
            LocalDateTime desde, LocalDateTime hasta, EstadoFranja estado);

    /**
     * Igual que el anterior, pero solo de UNA actividad (por ejemplo, solo natación libre).
     *
     *   ActividadId → WHERE actividad.id = ?  (Spring Data sigue la relación "actividad"
     *                 y compara su "id"; en SQL es simplemente franjas.actividad_id = ?)
     */
    @EntityGraph(attributePaths = {"actividad", "espacios", "espacios.espacio"})
    List<Franja> findByActividadIdAndInicioBetweenAndEstadoOrderByInicioAsc(
            Long actividadId, LocalDateTime desde, LocalDateTime hasta, EstadoFranja estado);
}