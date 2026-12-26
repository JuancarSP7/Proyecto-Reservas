package com.portfolio.reservas.controller;

import com.portfolio.reservas.config.SecurityConfig;
import com.portfolio.reservas.dto.ActividadResponse;
import com.portfolio.reservas.dto.EspacioResponse;
import com.portfolio.reservas.entity.TipoActividad;
import com.portfolio.reservas.entity.TipoEspacio;
import com.portfolio.reservas.security.ManejadorErroresSeguridad;
import com.portfolio.reservas.service.ActividadService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * TESTS DE LA CAPA WEB de ActividadController (GET /api/actividades).
 *
 * Aquí comprobamos lo que el test del service no puede ver:
 *   · que la URL llega al método correcto del controller
 *   · que el parámetro ?tipo= se convierte bien en el enum TipoActividad
 *   · que un tipo que no existe se responde con un 400 claro
 *   · que la respuesta se convierte bien a JSON
 *   · que la seguridad exige un token (401 sin él)
 *
 * El service es un MOCK: su lógica ya la comprueba ActividadServiceImplTest.
 *
 * ¿CÓMO SIMULAMOS EL TOKEN?
 * Con jwt() de spring-security-test, que "inyecta" en la petición un usuario
 * autenticado con JWT, con los roles que elijamos. No hace falta generar tokens
 * reales ni que servicio-usuarios esté funcionando.
 */

// @WebMvcTest → arranca SOLO la capa web, y solo con ActividadController.
// properties → la clave JWT para los tests (SecurityConfig la necesita para crear
// el JwtDecoder). El emisor ("servicio-usuarios") se toma de application.properties.
@WebMvcTest(
        controllers = ActividadController.class,
        properties = "seguridad.jwt.secreto=clave-de-prueba-solo-para-los-tests-123456")

// @Import → @WebMvcTest no carga nuestras clases @Configuration ni @Component.
// Sin esto, se usaría la seguridad por defecto de Spring, no la nuestra.
// (A diferencia de servicio-usuarios, aquí NO hace falta un mock de UserDetailsService,
// porque esta SecurityConfig no tiene login ni AuthenticationManager.)
@Import({SecurityConfig.class, ManejadorErroresSeguridad.class})
class ActividadControllerTest {

    // =====================================================================
    //  HERRAMIENTAS Y MOCKS
    // =====================================================================

    // MockMvc → simula peticiones HTTP sin arrancar un servidor real
    @Autowired
    private MockMvc mockMvc;

    // El service falso que recibirá ActividadController
    @MockitoBean
    private ActividadService actividadService;

    // =====================================================================
    //  DATOS DE PRUEBA
    // =====================================================================

    /**
     * Dos actividades de ejemplo, como las devolvería el service:
     * una de alquiler (con precio y 2 pistas) y una clase (sin precio, con 1 sala).
     * Orden del record ActividadResponse:
     * id, nombre, descripcion, tipo, aforoMaximo, precio, espacios.
     */
    private List<ActividadResponse> crearActividades() {
        ActividadResponse padel = new ActividadResponse(
                3L, "Pádel", "Alquiler de una pista completa", TipoActividad.ALQUILER, 1,
                new BigDecimal("20.00"),
                List.of(new EspacioResponse(17L, "Pista de pádel 1", TipoEspacio.PISTA_PADEL),
                        new EspacioResponse(18L, "Pista de pádel 2", TipoEspacio.PISTA_PADEL)));

        ActividadResponse yoga = new ActividadResponse(
                12L, "Yoga", "Posturas, respiración y relajación", TipoActividad.CLASE, 15,
                null,
                List.of(new EspacioResponse(24L, "Sala cuerpo y mente", TipoEspacio.SALA)));

        return List.of(padel, yoga);
    }

    // =====================================================================
    //  GET /api/actividades
    // =====================================================================

    /**
     * Sin token → 401 "No autenticado" (lo gestiona ManejadorErroresSeguridad).
     */
    @Test
    @DisplayName("GET /api/actividades sin token → 401 No autenticado")
    void listarActividades_devuelve401_sinToken() throws Exception {

        // ---------- WHEN + THEN ----------
        // Sin .with(jwt()): la petición va sin token
        mockMvc.perform(get("/api/actividades"))
                .andExpect(status().isUnauthorized())                              // 401
                .andExpect(header().string("WWW-Authenticate", "Bearer"))
                .andExpect(jsonPath("$.title").value("No autenticado"));

        // La seguridad corta la petición ANTES del controller
        verifyNoInteractions(actividadService);
    }

    /**
     * Con token y sin filtro → 200 con todas las actividades en JSON.
     * Basta con ROLE_USER: la regla es anyRequest().authenticated().
     */
    @Test
    @DisplayName("GET /api/actividades con token → 200 con las actividades y sus espacios")
    void listarActividades_devuelve200_conToken() throws Exception {

        // ---------- GIVEN ----------
        // null → el controller llama al service SIN tipo (no hay ?tipo= en la URL)
        when(actividadService.listarActividades(null)).thenReturn(crearActividades());

        // ---------- WHEN + THEN ----------
        mockMvc.perform(get("/api/actividades")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isOk())                                        // 200

                // $ es la raíz del JSON, que aquí es una LISTA.
                // $.length() → cuántos elementos tiene la lista
                .andExpect(jsonPath("$.length()").value(2))

                // $[0] → el primer elemento de la lista
                .andExpect(jsonPath("$[0].id").value(3))
                .andExpect(jsonPath("$[0].nombre").value("Pádel"))
                .andExpect(jsonPath("$[0].tipo").value("ALQUILER"))

                // Los espacios de la primera actividad, también convertidos a JSON
                .andExpect(jsonPath("$[0].espacios.length()").value(2))
                .andExpect(jsonPath("$[0].espacios[0].nombre").value("Pista de pádel 1"))

                // El segundo elemento: la clase
                .andExpect(jsonPath("$[1].nombre").value("Yoga"))
                .andExpect(jsonPath("$[1].tipo").value("CLASE"));

        // El controller llamó al service SIN filtro
        verify(actividadService).listarActividades(null);
    }

    /**
     * Con ?tipo=CLASE → Spring convierte el texto "CLASE" en el enum
     * TipoActividad.CLASE y se lo pasa al service.
     */
    @Test
    @DisplayName("GET /api/actividades?tipo=CLASE → pasa el tipo al service")
    void listarActividades_filtraPorTipo() throws Exception {

        // ---------- GIVEN ----------
        when(actividadService.listarActividades(TipoActividad.CLASE)).thenReturn(List.of());

        // ---------- WHEN + THEN ----------
        // .param("tipo", "CLASE") → añade ?tipo=CLASE a la URL
        mockMvc.perform(get("/api/actividades")
                        .param("tipo", "CLASE")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));                       // lista vacía: []

        // Lo importante: el texto de la URL llegó al service como el enum correcto
        verify(actividadService).listarActividades(TipoActividad.CLASE);
    }

    /**
     * Con un tipo que no existe (?tipo=NATACION) → 400 "Parámetro no válido".
     * Spring no puede convertir "NATACION" en un TipoActividad y lanza
     * MethodArgumentTypeMismatchException, que convierte ManejadorGlobalExcepciones.
     */
    @Test
    @DisplayName("GET /api/actividades?tipo=NATACION → 400 Parámetro no válido")
    void listarActividades_devuelve400_siElTipoNoExiste() throws Exception {

        // ---------- WHEN + THEN ----------
        mockMvc.perform(get("/api/actividades")
                        .param("tipo", "NATACION")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isBadRequest())                                // 400
                .andExpect(jsonPath("$.title").value("Parámetro no válido"))
                .andExpect(jsonPath("$.detail")
                        .value("El valor 'NATACION' no es válido para el parámetro 'tipo'"));

        // El error ocurre al convertir el parámetro, ANTES de llamar al service
        verifyNoInteractions(actividadService);
    }
}