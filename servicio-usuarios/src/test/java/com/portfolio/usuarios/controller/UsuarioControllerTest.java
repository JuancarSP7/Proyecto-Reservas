package com.portfolio.usuarios.controller;

import com.portfolio.usuarios.config.SecurityConfig;
import com.portfolio.usuarios.dto.UsuarioResponse;
import com.portfolio.usuarios.exception.RecursoNoEncontradoException;
import com.portfolio.usuarios.security.ManejadorErroresSeguridad;
import com.portfolio.usuarios.service.UsuarioService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.Set;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * TESTS DE LA CAPA WEB de UsuarioController (endpoints PROTEGIDOS con JWT).
 *
 * Aquí lo más importante es comprobar la SEGURIDAD de cada endpoint:
 *   · sin token                      → 401
 *   · con token, pero sin el rol     → 403
 *   · con token y con el rol         → 200
 * Y además que los datos del usuario se sacan del token (GET /me).
 *
 * ¿CÓMO SIMULAMOS EL TOKEN?
 * No generamos tokens reales (no hay login en estos tests). spring-security-test
 * nos da jwt(), que "inyecta" en la petición un usuario autenticado con JWT,
 * con los datos (subject) y los roles que nosotros elijamos:
 *
 *   .with(jwt().jwt(token -> token.subject("ana@mail.com"))
 *              .authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
 *
 * Es como si la petición trajera un token válido de Ana con rol ADMIN.
 * La firma y la caducidad del token NO se comprueban aquí: eso es trabajo
 * del JwtDecoder, y ya lo probamos a mano con el token manipulado.
 */

// Igual que en AuthControllerTest: solo la capa web, solo con UsuarioController,
// y con una clave de prueba para que SecurityConfig pueda crear el JwtEncoder/JwtDecoder.
@WebMvcTest(
        controllers = UsuarioController.class,
        properties = "seguridad.jwt.secreto=clave-de-prueba-solo-para-los-tests-123456")

// Cargamos NUESTRA configuración de seguridad (reglas por rol, 401/403 en ProblemDetail).
@Import({SecurityConfig.class, ManejadorErroresSeguridad.class})
class UsuarioControllerTest {

    // =====================================================================
    //  HERRAMIENTAS Y MOCKS
    // =====================================================================

    @Autowired
    private MockMvc mockMvc;

    // El service falso que recibirá UsuarioController
    @MockitoBean
    private UsuarioService usuarioService;

    // ¿Por qué un UserDetailsService, si este controller no lo usa?
    // Porque SecurityConfig define el bean AuthenticationManager, y para crearlo
    // pide un UserDetailsService (nuestro UsuarioDetallesService). @WebMvcTest no
    // carga UsuarioDetallesService (es un @Service), así que, sin este mock,
    // Spring no podría arrancar y TODOS los tests fallarían con
    // "Failed to load ApplicationContext".
    // (En AuthControllerTest no hacía falta porque allí sustituimos directamente
    // el AuthenticationManager por un mock.)
    @MockitoBean
    private UserDetailsService userDetailsService;

    // =====================================================================
    //  DATOS DE PRUEBA
    // =====================================================================

    private static final String EMAIL_ANA = "ana@mail.com";

    /**
     * Respuesta que "devolverá" el service falso.
     * Orden del record UsuarioResponse: id, nombre, apellidos, email, activo, fechaRegistro, roles.
     */
    private UsuarioResponse crearRespuestaAna() {
        return new UsuarioResponse(
                1L,
                "Ana",
                "López García",
                EMAIL_ANA,
                true,
                LocalDateTime.of(2026, 12, 5, 12, 0),
                Set.of("ROLE_USER", "ROLE_ADMIN"));
    }

    // =====================================================================
    //  GET /api/usuarios/me
    // =====================================================================

    /**
     * Sin token → 401 "No autenticado" (lo gestiona ManejadorErroresSeguridad).
     */
    @Test
    @DisplayName("GET /me sin token → 401 No autenticado")
    void obtenerMisDatos_devuelve401_sinToken() throws Exception {

        // ---------- WHEN + THEN ----------
        // No usamos .with(jwt()): la petición va sin token.
        mockMvc.perform(get("/api/usuarios/me"))
                .andExpect(status().isUnauthorized())                              // 401
                .andExpect(header().string("WWW-Authenticate", "Bearer"))          // la añadimos nosotros
                .andExpect(jsonPath("$.title").value("No autenticado"));

        // La seguridad corta la petición ANTES del controller: el service no se usa
        verifyNoInteractions(usuarioService);
    }

    /**
     * Con token → 200 con los datos del DUEÑO DEL TOKEN.
     * El email no va en la URL: el controller lo saca del "subject" del token.
     */
    @Test
    @DisplayName("GET /me con token → 200 con los datos del dueño del token")
    void obtenerMisDatos_devuelve200_conToken() throws Exception {

        // ---------- GIVEN ----------
        when(usuarioService.buscarPorEmail(EMAIL_ANA)).thenReturn(crearRespuestaAna());

        // ---------- WHEN + THEN ----------
        // jwt().jwt(token -> token.subject(...)) → simula un token cuyo "sub" es el email de Ana.
        // Basta con ROLE_USER: la regla de /me solo exige estar autenticado.
        mockMvc.perform(get("/api/usuarios/me")
                        .with(jwt()
                                .jwt(token -> token.subject(EMAIL_ANA))
                                .authorities(new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isOk())                                        // 200
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.email").value(EMAIL_ANA))
                .andExpect(jsonPath("$.password").doesNotExist());

        // Lo importante: el controller buscó al usuario con el email QUE VENÍA EN EL TOKEN
        verify(usuarioService).buscarPorEmail(EMAIL_ANA);
    }

    // =====================================================================
    //  GET /api/usuarios/{id}   (solo ROLE_ADMIN)
    // =====================================================================

    /**
     * Token válido pero SIN rol ADMIN → 403 "Acceso denegado".
     * Es el caso de Luis que probamos a mano en Swagger.
     */
    @Test
    @DisplayName("GET /{id} con token de USER → 403 Acceso denegado")
    void buscarPorId_devuelve403_siElUsuarioNoEsAdmin() throws Exception {

        // ---------- WHEN + THEN ----------
        mockMvc.perform(get("/api/usuarios/1")
                        .with(jwt()
                                .jwt(token -> token.subject("luis@mail.com"))
                                .authorities(new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isForbidden())                                 // 403
                .andExpect(jsonPath("$.title").value("Acceso denegado"));

        // La regla hasRole("ADMIN") corta antes de llegar al controller
        verifyNoInteractions(usuarioService);
    }

    /**
     * Token con rol ADMIN → 200 con los datos del usuario pedido.
     */
    @Test
    @DisplayName("GET /{id} con token de ADMIN → 200 con el usuario")
    void buscarPorId_devuelve200_siElUsuarioEsAdmin() throws Exception {

        // ---------- GIVEN ----------
        when(usuarioService.buscarPorId(1L)).thenReturn(crearRespuestaAna());

        // ---------- WHEN + THEN ----------
        mockMvc.perform(get("/api/usuarios/1")
                        .with(jwt()
                                .jwt(token -> token.subject(EMAIL_ANA))
                                .authorities(
                                        new SimpleGrantedAuthority("ROLE_USER"),
                                        new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isOk())                                        // 200
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.email").value(EMAIL_ANA));

        // {id} de la URL → @PathVariable Long id = 1
        verify(usuarioService).buscarPorId(1L);
    }

    /**
     * Token con rol ADMIN, pero el usuario pedido no existe → 404.
     */
    @Test
    @DisplayName("GET /{id} con token de ADMIN e id inexistente → 404")
    void buscarPorId_devuelve404_siElUsuarioNoExiste() throws Exception {

        // ---------- GIVEN ----------
        when(usuarioService.buscarPorId(99L))
                .thenThrow(new RecursoNoEncontradoException("No existe ningún usuario con id 99"));

        // ---------- WHEN + THEN ----------
        mockMvc.perform(get("/api/usuarios/99")
                        .with(jwt()
                                .jwt(token -> token.subject(EMAIL_ANA))
                                .authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isNotFound())                                  // 404
                .andExpect(jsonPath("$.title").value("Recurso no encontrado"))
                .andExpect(jsonPath("$.detail").value("No existe ningún usuario con id 99"));
    }
}