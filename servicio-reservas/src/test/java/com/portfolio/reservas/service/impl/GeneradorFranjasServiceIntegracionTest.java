package com.portfolio.reservas.service.impl;

import com.portfolio.reservas.TestcontainersConfiguration;
import com.portfolio.reservas.entity.DiaCierre;
import com.portfolio.reservas.entity.EstadoFranja;
import com.portfolio.reservas.entity.Franja;
import com.portfolio.reservas.repository.DiaCierreRepository;
import com.portfolio.reservas.repository.FranjaRepository;
import com.portfolio.reservas.service.GeneradorFranjasService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests de INTEGRACIÓN del generador de franjas.
 *
 * A diferencia de ActividadServiceImplTest (que usa mocks), aquí el generador trabaja
 * con una base de datos PostgreSQL REAL (Testcontainers) con las 4 migraciones
 * aplicadas: el catálogo de la V2 y el horario de clases de la V4. Así comprobamos
 * que genera las franjas correctas con los datos de verdad.
 *
 * @DataJpaTest → carga solo la parte de base de datos (entidades, repositorios, Flyway).
 *   Además, cada test va en una transacción que se DESHACE al terminar (rollback):
 *   las franjas que crea un test no las ve el siguiente. Todos empiezan sin franjas.
 * @Import → añade la configuración de Testcontainers y el generador, que no es un
 *   repositorio y @DataJpaTest no lo cargaría por sí solo.
 * @ActiveProfiles("test") → usa application-test.properties.
 *
 * Fechas fijas de enero de 2027 (así el test no depende del día en que se ejecute):
 *   lunes 4 → día normal entre semana (L-V: de 08:00 a 22:00)
 *   miércoles 6 → Reyes, para probar un día de cierre
 *   sábado 9 → fin de semana (S-D: de 09:00 a 14:00)
 */
@DataJpaTest
@Import({TestcontainersConfiguration.class, GeneradorFranjasServiceImpl.class})
@ActiveProfiles("test")
class GeneradorFranjasServiceIntegracionTest {

    private static final LocalDate LUNES = LocalDate.of(2027, 1, 4);
    private static final LocalDate MIERCOLES_DE_REYES = LocalDate.of(2027, 1, 6);
    private static final LocalDate SABADO = LocalDate.of(2027, 1, 9);

    @Autowired
    private GeneradorFranjasService generadorFranjasService;

    @Autowired
    private FranjaRepository franjaRepository;

    @Autowired
    private DiaCierreRepository diaCierreRepository;

    // ===================== UN DÍA ENTRE SEMANA =====================

    @Test
    @DisplayName("Un lunes genera 286 franjas: 8 clases y 278 de uso libre y alquiler")
    void unLunesGenera286Franjas() {
        int creadas = generadorFranjasService.generarFranjas(LUNES);

        // Uso libre y alquiler: 20 espacios (8 calles de piscina, 8 de atletismo y
        // 4 pistas de pádel) x 14 horas (de 08:00 a 21:00) = 280, menos 2 (las calles
        // 7 y 8 a las 11:00, ocupadas por el aquagym) = 278. Más las 8 clases = 286.
        assertThat(creadas).isEqualTo(286);
        // Comprobamos también que están guardadas en la base de datos
        assertThat(franjaRepository.count()).isEqualTo(286);
    }

    @Test
    @DisplayName("Un lunes genera las 8 clases del horario semanal")
    void unLunesGeneraLasClasesDelHorario() {
        generadorFranjasService.generarFranjas(LUNES);

        // Las franjas de las clases son las que tienen horario de clase
        List<Franja> clases = franjaRepository.findAll().stream()
                .filter(franja -> franja.getHorarioClase() != null)
                .toList();

        // extracting → saca de cada franja el nombre de su actividad, para comparar
        // la lista de nombres. containsExactlyInAnyOrder → estos 8 y ninguno más,
        // en cualquier orden.
        assertThat(clases)
                .extracting(franja -> franja.getActividad().getNombre())
                .containsExactlyInAnyOrder("Aerobic", "Aquagym", "Body pump", "Boxeo",
                        "Ciclo indoor", "Estiramientos", "Yoga", "Zumba");
    }

    @Test
    @DisplayName("La franja de boxeo copia los datos de la actividad y del horario")
    void laClaseDeBoxeoCopiaLosDatosDeLaActividadYDelHorario() {
        generadorFranjasService.generarFranjas(LUNES);

        List<Franja> boxeo = franjasDe("Boxeo");

        assertThat(boxeo).hasSize(1);
        Franja franja = boxeo.getFirst();

        assertThat(franja.getInicio()).isEqualTo(LocalDateTime.of(2027, 1, 4, 19, 0));
        assertThat(franja.getFin()).isEqualTo(LocalDateTime.of(2027, 1, 4, 20, 0));
        assertThat(franja.getAforoMaximo()).isEqualTo(12);      // copiado de la actividad
        assertThat(franja.getPlazasOcupadas()).isZero();         // todavía sin reservas
        assertThat(franja.getPrecio()).isNull();                 // las clases van en la cuota
        assertThat(franja.getMonitorId()).isEqualTo(1001L);      // Carlos, copiado del horario
        assertThat(franja.getEstado()).isEqualTo(EstadoFranja.ABIERTA);
        assertThat(nombresDeEspacios(franja)).containsExactly("Sala de combate");
    }

    @Test
    @DisplayName("El aquagym ocupa las calles 7 y 8, y a esa hora no hay natación libre en ellas")
    void elAquagymOcupaSusCallesYEnEllasNoHayNatacionLibre() {
        generadorFranjasService.generarFranjas(LUNES);

        // La franja del aquagym ocupa las DOS calles
        Franja aquagym = franjasDe("Aquagym").getFirst();
        assertThat(nombresDeEspacios(aquagym))
                .containsExactlyInAnyOrder("Piscina - Calle 7", "Piscina - Calle 8");

        // A las 11:00, la natación libre solo está en las otras 6 calles (RN-13)
        LocalDateTime lasOnce = LocalDateTime.of(2027, 1, 4, 11, 0);
        List<String> callesConNatacionALasOnce = franjasDe("Natación libre").stream()
                .filter(franja -> franja.getInicio().equals(lasOnce))
                .flatMap(franja -> nombresDeEspacios(franja).stream())
                .toList();

        assertThat(callesConNatacionALasOnce)
                .hasSize(6)
                .doesNotContain("Piscina - Calle 7", "Piscina - Calle 8");
    }

    @Test
    @DisplayName("Las franjas de natación libre copian el aforo y el precio, y no tienen monitor")
    void laNatacionLibreCopiaAforoYPrecio() {
        generadorFranjasService.generarFranjas(LUNES);

        // allSatisfy → comprueba que TODAS las franjas de natación libre cumplen esto
        assertThat(franjasDe("Natación libre")).allSatisfy(franja -> {
            assertThat(franja.getAforoMaximo()).isEqualTo(3);
            // isEqualByComparingTo → compara BigDecimal por su VALOR. Con isEqualTo,
            // 5.00 y 5.0 serían distintos porque tienen distinto número de decimales.
            assertThat(franja.getPrecio()).isEqualByComparingTo("5.00");
            assertThat(franja.getMonitorId()).isNull();
            assertThat(franja.getHorarioClase()).isNull();
            assertThat(franja.getEspacios()).hasSize(1);   // una calle por franja
        });
    }

    // ===================== FIN DE SEMANA =====================

    @Test
    @DisplayName("Un sábado usa el horario de fin de semana: 106 franjas entre las 9:00 y las 13:00")
    void unSabadoUsaElHorarioDeFinDeSemana() {
        int creadas = generadorFranjasService.generarFranjas(SABADO);

        // 6 clases (los sábados no hay aquagym, así que no se pierde ninguna hora)
        // + 20 espacios x 5 horas (de 09:00 a 13:00) = 106
        assertThat(creadas).isEqualTo(106);

        // Ninguna franja empieza antes de las 9:00 ni después de las 13:00
        // (la de las 13:00 termina a las 14:00, a la hora del cierre)
        assertThat(franjaRepository.findAll())
                .allSatisfy(franja -> assertThat(franja.getInicio().getHour()).isBetween(9, 13));
    }

    // ===================== DÍA DE CIERRE Y DUPLICADOS =====================

    @Test
    @DisplayName("Un día de cierre no genera ninguna franja")
    void unDiaDeCierreNoGeneraFranjas() {
        // Preparamos: el centro cierra el día de Reyes
        DiaCierre reyes = new DiaCierre();
        reyes.setFecha(MIERCOLES_DE_REYES);
        reyes.setMotivo("Festivo nacional: Reyes");
        diaCierreRepository.save(reyes);

        int creadas = generadorFranjasService.generarFranjas(MIERCOLES_DE_REYES);

        assertThat(creadas).isZero();
        assertThat(franjaRepository.count()).isZero();
    }

    @Test
    @DisplayName("Si se ejecuta dos veces el mismo día, la segunda no crea nada")
    void siSeEjecutaDosVecesNoDuplicaLasFranjas() {
        int primeraVez = generadorFranjasService.generarFranjas(LUNES);
        int segundaVez = generadorFranjasService.generarFranjas(LUNES);

        assertThat(primeraVez).isEqualTo(286);
        assertThat(segundaVez).isZero();
        assertThat(franjaRepository.count()).isEqualTo(286);   // siguen siendo 286
    }

    // ===================== MÉTODOS DE AYUDA =====================

    /**
     * Devuelve las franjas guardadas de una actividad, buscándola por su nombre.
     */
    private List<Franja> franjasDe(String nombreActividad) {
        return franjaRepository.findAll().stream()
                .filter(franja -> franja.getActividad().getNombre().equals(nombreActividad))
                .toList();
    }

    /**
     * Devuelve los nombres de los espacios que ocupa una franja.
     * Por ejemplo, para el aquagym: ["Piscina - Calle 7", "Piscina - Calle 8"].
     */
    private List<String> nombresDeEspacios(Franja franja) {
        return franja.getEspacios().stream()
                .map(franjaEspacio -> franjaEspacio.getEspacio().getNombre())
                .toList();
    }
}