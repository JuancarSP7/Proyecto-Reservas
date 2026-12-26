package com.portfolio.reservas.service.impl;

import com.portfolio.reservas.dto.EspacioResponse;
import com.portfolio.reservas.dto.FranjaResponse;
import com.portfolio.reservas.entity.EstadoFranja;
import com.portfolio.reservas.entity.Franja;
import com.portfolio.reservas.entity.TipoActividad;
import com.portfolio.reservas.entity.TipoEspacio;
import com.portfolio.reservas.mapper.FranjaMapper;
import com.portfolio.reservas.repository.FranjaRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Tests UNITARIOS de FranjaServiceImpl.
 *
 * Igual que en ActividadServiceImplTest:
 *   @ExtendWith(MockitoExtension.class) → activa Mockito en JUnit 5 (en modo estricto:
 *                                         falla si preparamos un "when" que no se usa).
 *   @Mock        → crea objetos FALSOS del repositorio y del mapper. Por defecto, sus
 *                  métodos no hacen nada y devuelven valores vacíos (una lista vacía...).
 *   @InjectMocks → crea un FranjaServiceImpl REAL y le pasa los mocks por el constructor.
 *
 * No hay base de datos ni Spring: solo comprobamos que el servicio llama al
 * repositorio con los parámetros correctos y devuelve lo que le da el mapper.
 */
@ExtendWith(MockitoExtension.class)
class FranjaServiceImplTest {

    // Lunes 4 de enero de 2027: una fecha fija para los tests
    private static final LocalDate LUNES = LocalDate.of(2027, 1, 4);
    private static final LocalDateTime LUNES_00_00 = LocalDateTime.of(2027, 1, 4, 0, 0);
    private static final LocalDateTime LUNES_23_59 = LocalDateTime.of(2027, 1, 4, 23, 59);

    @Mock
    private FranjaRepository franjaRepository;

    @Mock
    private FranjaMapper franjaMapper;

    @InjectMocks
    private FranjaServiceImpl franjaService;

    // ===================== FECHA =====================

    @Test
    @DisplayName("Sin fecha, busca las franjas abiertas de hoy")
    void sinFechaBuscaLasFranjasDeHoy() {
        // Calculamos "hoy" igual que el servicio, con la zona horaria del centro.
        // (Solo podría fallar si el test se ejecutara justo al dar las 00:00,
        // entre que el servicio calcula su "hoy" y nosotros el nuestro.)
        LocalDate hoy = LocalDate.now(ZoneId.of("Europe/Madrid"));

        franjaService.listarFranjas(null, null);

        // verify → comprueba que se llamó al método del mock con ESTOS parámetros exactos
        verify(franjaRepository).findByInicioBetweenAndEstadoOrderByInicioAscActividadNombreAsc(
                hoy.atStartOfDay(), hoy.atTime(23, 59), EstadoFranja.ABIERTA);
    }

    @Test
    @DisplayName("Con fecha, busca las franjas abiertas de ese día (de 00:00 a 23:59)")
    void conFechaBuscaLasFranjasDeEseDia() {
        franjaService.listarFranjas(LUNES, null);

        verify(franjaRepository).findByInicioBetweenAndEstadoOrderByInicioAscActividadNombreAsc(
                LUNES_00_00, LUNES_23_59, EstadoFranja.ABIERTA);
    }

    // ===================== ACTIVIDAD =====================

    @Test
    @DisplayName("Con actividad, usa la consulta filtrada por actividad y nunca la general")
    void conActividadUsaLaConsultaFiltrada() {
        franjaService.listarFranjas(LUNES, 1L);

        verify(franjaRepository).findByActividadIdAndInicioBetweenAndEstadoOrderByInicioAsc(
                1L, LUNES_00_00, LUNES_23_59, EstadoFranja.ABIERTA);

        // never() → comprueba que este método NO se ha llamado nunca.
        // any() → "con cualquier valor": nos da igual con qué parámetros, no debe llamarse.
        verify(franjaRepository, never())
                .findByInicioBetweenAndEstadoOrderByInicioAscActividadNombreAsc(any(), any(), any());
    }

    @Test
    @DisplayName("Sin actividad, usa la consulta general y nunca la filtrada")
    void sinActividadUsaLaConsultaGeneral() {
        franjaService.listarFranjas(LUNES, null);

        verify(franjaRepository).findByInicioBetweenAndEstadoOrderByInicioAscActividadNombreAsc(
                LUNES_00_00, LUNES_23_59, EstadoFranja.ABIERTA);

        // anyLong() → cualquier Long (para el parámetro actividadId)
        verify(franjaRepository, never())
                .findByActividadIdAndInicioBetweenAndEstadoOrderByInicioAsc(anyLong(), any(), any(), any());
    }

    // ===================== RESULTADO =====================

    @Test
    @DisplayName("Devuelve las franjas que le da el mapper, sin cambiarlas")
    void devuelveLasFranjasDelMapper() {
        // Preparamos: el repositorio devuelve una franja...
        List<Franja> franjas = List.of(new Franja());
        when(franjaRepository.findByInicioBetweenAndEstadoOrderByInicioAscActividadNombreAsc(
                LUNES_00_00, LUNES_23_59, EstadoFranja.ABIERTA))
                .thenReturn(franjas);

        // ...y el mapper la convierte en este DTO
        FranjaResponse natacion = new FranjaResponse(
                10L, 1L, "Natación libre", TipoActividad.USO_LIBRE,
                LocalDateTime.of(2027, 1, 4, 9, 0), LocalDateTime.of(2027, 1, 4, 10, 0),
                3, 3, new BigDecimal("5.00"), EstadoFranja.ABIERTA,
                List.of(new EspacioResponse(1L, "Piscina - Calle 1", TipoEspacio.CALLE_PISCINA)));
        when(franjaMapper.aResponse(franjas)).thenReturn(List.of(natacion));

        // Ejecutamos
        List<FranjaResponse> resultado = franjaService.listarFranjas(LUNES, null);

        // Comprobamos: devuelve exactamente lo que dio el mapper
        assertThat(resultado).containsExactly(natacion);
    }
}