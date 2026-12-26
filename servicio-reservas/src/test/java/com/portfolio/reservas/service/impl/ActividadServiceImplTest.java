package com.portfolio.reservas.service.impl;

import com.portfolio.reservas.dto.ActividadResponse;
import com.portfolio.reservas.entity.Actividad;
import com.portfolio.reservas.entity.TipoActividad;
import com.portfolio.reservas.mapper.ActividadMapper;
import com.portfolio.reservas.repository.ActividadRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * TESTS UNITARIOS de ActividadServiceImpl.
 *
 * "Unitario" = probamos UNA sola clase, aislada de todo lo demás:
 *   · NO se arranca Spring (por eso son muy rápidos).
 *   · NO hay base de datos.
 *   · El repositorio y el mapper son MOCKS: objetos "de mentira" a los que
 *     les decimos qué devolver en cada test.
 *
 * ¿Qué lógica tiene este service? Poca, pero importante:
 *   1. Si NO se indica tipo, usa la consulta que trae TODAS las actividades.
 *   2. Si se indica tipo, usa la consulta que FILTRA por tipo.
 *   3. Convierte cada entidad en un DTO con el mapper, sin cambiar el orden.
 * Eso es lo que comprobamos.
 *
 * Cada test sigue el esquema GIVEN / WHEN / THEN:
 *   GIVEN (dado que...) → preparamos los datos y le decimos a los mocks qué devolver
 *   WHEN  (cuando...)   → llamamos al método que queremos probar
 *   THEN  (entonces...) → comprobamos el resultado
 */
// @ExtendWith(MockitoExtension.class) → activa Mockito: antes de cada test crea los
// mocks (@Mock) y los inyecta en la clase que probamos (@InjectMocks).
// Trabaja en modo "estricto": si programamos un mock y no se usa, el test falla.
@ExtendWith(MockitoExtension.class)
class ActividadServiceImplTest {

    // =====================================================================
    //  MOCKS Y LA CLASE QUE PROBAMOS
    // =====================================================================

    @Mock
    private ActividadRepository actividadRepository;

    @Mock
    private ActividadMapper actividadMapper;

    // Mockito crea un ActividadServiceImpl DE VERDAD y le pasa los dos mocks
    // por el constructor (el que genera @RequiredArgsConstructor).
    @InjectMocks
    private ActividadServiceImpl actividadService;

    // =====================================================================
    //  MÉTODOS DE AYUDA
    // =====================================================================

    /**
     * Crea una actividad como si viniera de la base de datos.
     * Solo rellenamos lo necesario para los tests.
     */
    private Actividad crearActividad(Long id, String nombre, TipoActividad tipo) {
        Actividad actividad = new Actividad();
        actividad.setId(id);
        actividad.setNombre(nombre);
        actividad.setTipo(tipo);
        return actividad;
    }

    /**
     * Crea el DTO que "devolverá" el mapper falso para una actividad.
     * Orden del record ActividadResponse:
     * id, nombre, descripcion, tipo, aforoMaximo, precio, espacios.
     */
    private ActividadResponse crearRespuesta(Actividad actividad) {
        return new ActividadResponse(
                actividad.getId(),
                actividad.getNombre(),
                null,
                actividad.getTipo(),
                10,
                null,
                List.of());
    }

    // =====================================================================
    //  listarActividades()
    // =====================================================================

    /**
     * Sin tipo → usa la consulta de TODAS las actividades y NO la del filtro.
     * Además, el resultado mantiene el orden que devuelve el repositorio.
     */
    @Test
    @DisplayName("listarActividades sin tipo: devuelve todas, en el orden del repositorio")
    void listarActividades_sinTipo_devuelveTodas() {

        // ---------- GIVEN ----------
        Actividad padel = crearActividad(3L, "Pádel", TipoActividad.ALQUILER);
        Actividad yoga = crearActividad(12L, "Yoga", TipoActividad.CLASE);
        ActividadResponse respuestaPadel = crearRespuesta(padel);
        ActividadResponse respuestaYoga = crearRespuesta(yoga);

        // El repositorio devuelve las actividades ya ordenadas (ALQUILER antes que CLASE)
        when(actividadRepository.findAllByOrderByTipoAscNombreAsc()).thenReturn(List.of(padel, yoga));

        // El mapper convierte cada una en su DTO
        when(actividadMapper.aResponse(padel)).thenReturn(respuestaPadel);
        when(actividadMapper.aResponse(yoga)).thenReturn(respuestaYoga);

        // ---------- WHEN ----------
        // null → sin filtro de tipo
        List<ActividadResponse> resultado = actividadService.listarActividades(null);

        // ---------- THEN ----------
        // containsExactly → estos elementos, EN ESTE ORDEN (si el service los
        // desordenara, el test fallaría)
        assertThat(resultado).containsExactly(respuestaPadel, respuestaYoga);

        // La consulta con filtro NO se ha usado.
        // any() → "con cualquier valor": comprobamos que no se llamó con ninguno.
        verify(actividadRepository, never()).findByTipoOrderByNombreAsc(any());
    }

    /**
     * Con tipo → usa la consulta que FILTRA por ese tipo y NO la de todas.
     */
    @Test
    @DisplayName("listarActividades con tipo: devuelve solo las de ese tipo")
    void listarActividades_conTipo_devuelveSoloLasDeEseTipo() {

        // ---------- GIVEN ----------
        Actividad boxeo = crearActividad(5L, "Boxeo", TipoActividad.CLASE);
        Actividad yoga = crearActividad(12L, "Yoga", TipoActividad.CLASE);
        ActividadResponse respuestaBoxeo = crearRespuesta(boxeo);
        ActividadResponse respuestaYoga = crearRespuesta(yoga);

        when(actividadRepository.findByTipoOrderByNombreAsc(TipoActividad.CLASE))
                .thenReturn(List.of(boxeo, yoga));
        when(actividadMapper.aResponse(boxeo)).thenReturn(respuestaBoxeo);
        when(actividadMapper.aResponse(yoga)).thenReturn(respuestaYoga);

        // ---------- WHEN ----------
        List<ActividadResponse> resultado = actividadService.listarActividades(TipoActividad.CLASE);

        // ---------- THEN ----------
        assertThat(resultado).containsExactly(respuestaBoxeo, respuestaYoga);

        // La consulta de TODAS no se ha usado
        verify(actividadRepository, never()).findAllByOrderByTipoAscNombreAsc();
    }

    /**
     * Si no hay actividades → devuelve una lista VACÍA (no null) y el mapper
     * no se usa, porque no hay nada que convertir.
     */
    @Test
    @DisplayName("listarActividades: devuelve una lista vacía si no hay actividades")
    void listarActividades_devuelveListaVacia_siNoHayActividades() {

        // ---------- GIVEN ----------
        when(actividadRepository.findByTipoOrderByNombreAsc(TipoActividad.ALQUILER))
                .thenReturn(List.of());

        // ---------- WHEN ----------
        List<ActividadResponse> resultado = actividadService.listarActividades(TipoActividad.ALQUILER);

        // ---------- THEN ----------
        // isEmpty() → la lista existe pero no tiene elementos.
        // Devolver una lista vacía (y no null) es una buena práctica: quien llama
        // puede recorrerla sin comprobar antes si es null, y el JSON sale como [].
        assertThat(resultado).isEmpty();

        verifyNoInteractions(actividadMapper);
    }
}