package com.portfolio.reservas.repository;

import com.portfolio.reservas.TestcontainersConfiguration;
import com.portfolio.reservas.entity.Actividad;
import com.portfolio.reservas.entity.Espacio;
import com.portfolio.reservas.entity.TipoActividad;
import jakarta.persistence.EntityManager;
import org.hibernate.Hibernate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * TESTS DE INTEGRACIÓN de ActividadRepository contra una base de datos PostgreSQL
 * REAL, creada por Testcontainers.
 *
 * La base de datos empieza vacía y Flyway ejecuta las migraciones:
 *   · V1 → crea las tablas del catálogo
 *   · V2 → inserta el Polideportivo Municipal, sus espacios y las 15 actividades
 * Así, estos tests comprueban también que las migraciones son correctas.
 *
 * ¿Qué comprueban que no comprobaban los tests del service y del controller?
 * Allí el repositorio era un MOCK con datos inventados. Aquí es el de verdad:
 *   · que las consultas generadas a partir del nombre de los métodos funcionan y ordenan bien
 *   · que el @EntityGraph trae los espacios en la misma consulta (sin el "problema N+1")
 *   · que las restricciones de la base de datos se cumplen
 */

// @DataJpaTest → arranca SOLO la capa de datos: entidades, repositorios, Hibernate y Flyway.
// Cada test se ejecuta dentro de una transacción que se DESHACE al terminar,
// así que lo que guarde un test no afecta a los demás.
@DataJpaTest

// El PostgreSQL de usar y tirar de Testcontainers
@Import(TestcontainersConfiguration.class)

// Perfil "test": no usa la base de datos de desarrollo ni el .env
@ActiveProfiles("test")
class ActividadRepositoryTest {

    @Autowired
    private ActividadRepository actividadRepository;

    // EntityManager → para "obligar" a Hibernate a olvidar lo que tiene en memoria (clear),
    // de forma que las consultas lean de verdad de PostgreSQL.
    @Autowired
    private EntityManager entityManager;

    // =====================================================================
    //  findAllByOrderByTipoAscNombreAsc()
    // =====================================================================

    /**
     * La migración V2 inserta 15 actividades, y la consulta las devuelve todas
     * ordenadas por tipo (ALQUILER, CLASE, USO_LIBRE) y, dentro de cada tipo, por nombre.
     */
    @Test
    @DisplayName("findAll...: devuelve las 15 actividades de la V2, ordenadas por tipo y nombre")
    void findAll_devuelveLasQuinceActividades_ordenadas() {

        // ---------- WHEN ----------
        List<Actividad> actividades = actividadRepository.findAllByOrderByTipoAscNombreAsc();

        // ---------- THEN ----------
        assertThat(actividades).hasSize(15);

        // Los tipos se ordenan alfabéticamente: ALQUILER va primero y USO_LIBRE el último.
        // getFirst() / getLast() → el primer y el último elemento de la lista (Java 21).
        assertThat(actividades.getFirst().getNombre()).isEqualTo("Pádel");
        assertThat(actividades.getLast().getNombre()).isEqualTo("Natación libre");

        // extracting(...) → de cada actividad se queda con el NOMBRE de su tipo ("ALQUILER"...).
        // isSorted() → comprueba que esa lista de textos está en orden alfabético,
        // que es como ordena PostgreSQL la columna "tipo" (es un VARCHAR).
        assertThat(actividades)
                .extracting(actividad -> actividad.getTipo().name())
                .isSorted();
    }

    /**
     * El @EntityGraph del repositorio trae los espacios EN LA MISMA CONSULTA.
     * Comprobamos que, nada más leerlas, las listas de espacios ya están cargadas,
     * sin que Hibernate haya tenido que lanzar consultas adicionales.
     */
    @Test
    @DisplayName("findAll...: el @EntityGraph trae los espacios en la misma consulta (sin N+1)")
    void findAll_cargaLosEspacios_enLaMismaConsulta() {

        // ---------- GIVEN ----------
        // Vaciamos la memoria de Hibernate para que la consulta lea de PostgreSQL
        // y no reutilice nada que ya tuviera cargado.
        entityManager.clear();

        // ---------- WHEN ----------
        List<Actividad> actividades = actividadRepository.findAllByOrderByTipoAscNombreAsc();

        // ---------- THEN ----------
        // Hibernate.isInitialized(...) → dice si una relación LAZY ya está cargada.
        // Si el @EntityGraph no funcionara, devolvería false: los espacios estarían
        // "pendientes" y se cargarían después con una consulta por actividad (N+1).
        // allSatisfy(...) → comprueba la condición para TODAS las actividades de la lista.
        assertThat(actividades)
                .allSatisfy(actividad ->
                        assertThat(Hibernate.isInitialized(actividad.getEspacios())).isTrue());
    }

    /**
     * La relación N:M con los espacios (tabla actividad_espacios) se lee bien:
     * el pádel tiene sus 4 pistas y el aquagym, las calles 7 y 8 de la piscina.
     */
    @Test
    @DisplayName("findAll...: cada actividad tiene los espacios que inserta la V2")
    void findAll_cadaActividadTieneSusEspacios() {

        // ---------- WHEN ----------
        List<Actividad> actividades = actividadRepository.findAllByOrderByTipoAscNombreAsc();

        // ---------- THEN ----------
        // Buscamos dos actividades concretas en la lista por su nombre
        Actividad padel = buscarPorNombre(actividades, "Pádel");
        Actividad aquagym = buscarPorNombre(actividades, "Aquagym");

        assertThat(padel.getEspacios()).hasSize(4);

        // containsExactlyInAnyOrder → exactamente estos dos, en cualquier orden
        // (un Set no tiene orden)
        assertThat(aquagym.getEspacios())
                .extracting(Espacio::getNombre)
                .containsExactlyInAnyOrder("Piscina - Calle 7", "Piscina - Calle 8");
    }

    // =====================================================================
    //  findByTipoOrderByNombreAsc()
    // =====================================================================

    /**
     * Filtrando por CLASE → las 12 clases, sin precio, ordenadas por nombre.
     */
    @Test
    @DisplayName("findByTipo...: devuelve las 12 clases, sin precio y ordenadas por nombre")
    void findByTipo_devuelveLasDoceClases() {

        // ---------- WHEN ----------
        List<Actividad> clases = actividadRepository.findByTipoOrderByNombreAsc(TipoActividad.CLASE);

        // ---------- THEN ----------
        assertThat(clases).hasSize(12);

        // Todas son clases y ninguna tiene precio (van incluidas en la cuota)
        assertThat(clases).allSatisfy(clase -> {
            assertThat(clase.getTipo()).isEqualTo(TipoActividad.CLASE);
            assertThat(clase.getPrecio()).isNull();
        });

        // Ordenadas por nombre: la primera es Aerobic y la última Zumba
        assertThat(clases.getFirst().getNombre()).isEqualTo("Aerobic");
        assertThat(clases.getLast().getNombre()).isEqualTo("Zumba");
    }

    // =====================================================================
    //  Restricciones de la base de datos
    // =====================================================================

    /**
     * La restricción ck_actividades_precio_segun_tipo de la V1 impide guardar una
     * CLASE con precio (las clases van incluidas en la cuota). Aunque alguien se
     * saltara la lógica del service, la BASE DE DATOS no lo permitiría.
     */
    @Test
    @DisplayName("La base de datos no permite guardar una clase con precio")
    void guardar_lanzaExcepcion_siUnaClaseTienePrecio() {

        // ---------- GIVEN ----------
        Actividad claseConPrecio = new Actividad();
        claseConPrecio.setNombre("Clase de prueba");
        claseConPrecio.setTipo(TipoActividad.CLASE);
        claseConPrecio.setAforoMaximo(10);
        claseConPrecio.setPrecio(new BigDecimal("5.00"));   // ¡una clase con precio!

        // ---------- WHEN + THEN ----------
        // saveAndFlush → guarda y escribe en la base de datos EN ESE MOMENTO, para que
        // PostgreSQL compruebe la restricción ahora (con save() a secas podría retrasarse).
        // Spring traduce el error de PostgreSQL a DataIntegrityViolationException.
        assertThatThrownBy(() -> actividadRepository.saveAndFlush(claseConPrecio))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    // =====================================================================
    //  MÉTODO DE AYUDA
    // =====================================================================

    /**
     * Busca una actividad por su nombre dentro de una lista.
     *   stream()      → recorre la lista
     *   filter(...)   → se queda con la que tenga ese nombre
     *   findFirst()   → la primera que encuentre (devuelve un Optional)
     *   orElseThrow() → si no hay ninguna, lanza una excepción y el test falla
     */
    private Actividad buscarPorNombre(List<Actividad> actividades, String nombre) {
        return actividades.stream()
                .filter(actividad -> actividad.getNombre().equals(nombre))
                .findFirst()
                .orElseThrow();
    }
}