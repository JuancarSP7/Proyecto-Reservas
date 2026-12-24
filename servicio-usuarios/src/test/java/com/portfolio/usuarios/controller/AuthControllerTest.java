package com.portfolio.usuarios.controller;

import com.portfolio.usuarios.config.SecurityConfig;
import com.portfolio.usuarios.dto.RegistroUsuarioRequest;
import com.portfolio.usuarios.dto.TokenResponse;
import com.portfolio.usuarios.dto.UsuarioResponse;
import com.portfolio.usuarios.exception.EmailYaRegistradoException;
import com.portfolio.usuarios.security.ManejadorErroresSeguridad;
import com.portfolio.usuarios.security.TokenService;
import com.portfolio.usuarios.service.UsuarioService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * TESTS DE LA CAPA WEB de AuthController (registro y login).
 *
 * A diferencia de los tests unitarios del service, aquí SÍ arrancamos parte de
 * Spring: la capa web. Así comprobamos lo que el test del service no puede ver:
 *   · que cada URL llega al método correcto del controller
 *   · que el JSON de la petición se convierte bien en el DTO (y al revés)
 *   · que @Valid rechaza los datos incorrectos con un 400
 *   · que las excepciones se convierten en el código HTTP y el ProblemDetail correctos
 *   · que la seguridad deja pasar las peticiones públicas (sin token)
 *
 * Lo que NO probamos aquí es la lógica del service: el service es un mock.
 * Esa lógica ya la comprueba UsuarioServiceImplTest. Cada test prueba UNA capa.
 */

// @WebMvcTest → arranca SOLO la capa web de Spring, y solo con el controller indicado.
// Carga: AuthController, el @RestControllerAdvice (ManejadorGlobalExcepciones),
// la conversión JSON, la validación y la seguridad. NO carga: base de datos,
// repositorios ni services. Por eso arranca en pocos segundos.
//
// properties → propiedades que solo existen durante este test.
// SecurityConfig necesita la clave para firmar los tokens (seguridad.jwt.secreto).
// En lugar de depender del .env (que no existe en GitHub ni en un servidor de
// integración continua), le damos una clave de prueba de más de 32 bytes.
@WebMvcTest(
        controllers = AuthController.class,
        properties = "seguridad.jwt.secreto=clave-de-prueba-solo-para-los-tests-123456")

// @Import → @WebMvcTest NO carga nuestras clases @Configuration ni @Component.
// Sin esta línea, Spring usaría la seguridad POR DEFECTO (que bloquea todo y exige
// CSRF) y todos los POST darían 403. Importándolas, el test usa NUESTRAS reglas:
// login y registro públicos, CSRF desactivado y errores 401/403 en ProblemDetail.
@Import({SecurityConfig.class, ManejadorErroresSeguridad.class})
class AuthControllerTest {

    // =====================================================================
    //  HERRAMIENTAS Y MOCKS
    // =====================================================================

    // MockMvc → simula peticiones HTTP contra la aplicación sin arrancar un servidor real.
    // Lo crea @WebMvcTest; nosotros solo lo pedimos con @Autowired.
    // (En los tests se suele usar @Autowired en el campo porque JUnit crea la
    // clase de test, no Spring, y es la forma más sencilla.)
    @Autowired
    private MockMvc mockMvc;

    // @MockitoBean → crea un mock (como @Mock) y lo METE DENTRO de Spring,
    // sustituyendo al bean real. Así AuthController recibe estas dependencias falsas.
    // (Sustituye al antiguo @MockBean, eliminado en Spring Boot 4.)
    @MockitoBean
    private UsuarioService usuarioService;

    // También sustituimos el AuthenticationManager de SecurityConfig: en estos tests
    // no queremos comprobar contraseñas de verdad, solo decidir si el login
    // "sale bien" o "sale mal" y ver cómo responde el controller.
    @MockitoBean
    private AuthenticationManager authenticationManager;

    @MockitoBean
    private TokenService tokenService;

    // =====================================================================
    //  DATOS DE PRUEBA
    // =====================================================================

    private static final String EMAIL = "ana@mail.com";
    private static final String PASSWORD = "secreta123";

    /**
     * Respuesta que "devolverá" el service falso al registrar.
     * Orden del record UsuarioResponse: id, nombre, apellidos, email, activo, fechaRegistro, roles.
     */
    private UsuarioResponse crearRespuestaUsuario() {
        return new UsuarioResponse(
                1L,
                "Ana",
                "López García",
                EMAIL,
                true,
                LocalDateTime.of(2026, 12, 5, 12, 0),
                Set.of("ROLE_USER"));
    }

    // =====================================================================
    //  POST /api/auth/registro
    // =====================================================================

    /**
     * CASO BUENO: datos válidos → 201 Created, cabecera Location y el usuario en JSON
     * (sin contraseña).
     */
    @Test
    @DisplayName("POST /registro: datos válidos → 201 con Location y el usuario sin contraseña")
    void registrarUsuario_devuelve201_siLosDatosSonValidos() throws Exception {

        // ---------- GIVEN ----------
        // Text block (""" ... """) → el JSON se escribe tal cual, en varias líneas,
        // igual que lo escribiríamos en Postman o Swagger.
        String json = """
                {
                  "nombre": "Ana",
                  "apellidos": "López García",
                  "email": "ana@mail.com",
                  "password": "secreta123"
                }
                """;

        // any(RegistroUsuarioRequest.class) → "con cualquier RegistroUsuarioRequest".
        // El DTO lo crea Spring a partir del JSON, así que no tenemos el mismo objeto.
        when(usuarioService.registrarUsuario(any(RegistroUsuarioRequest.class)))
                .thenReturn(crearRespuestaUsuario());

        // ---------- WHEN + THEN ----------
        // perform(...) → lanza la petición simulada.
        //   post(url)                → método POST a esa URL
        //   contentType(JSON)        → cabecera Content-Type: application/json
        //   content(json)            → el cuerpo de la petición
        // andExpect(...) → cada línea es una comprobación sobre la respuesta.
        //
        // NOTA: no enviamos token. Si la petición pasa, demuestra que la regla
        // permitAll de SecurityConfig funciona para el registro.
        mockMvc.perform(post("/api/auth/registro")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isCreated())                                  // 201
                .andExpect(header().string("Location", "/api/usuarios/1"))        // dirección del nuevo usuario
                .andExpect(jsonPath("$.id").value(1))                             // $ = raíz del JSON
                .andExpect(jsonPath("$.email").value(EMAIL))
                .andExpect(jsonPath("$.roles[0]").value("ROLE_USER"))             // [0] = primer elemento
                .andExpect(jsonPath("$.password").doesNotExist());                // ¡nunca debe salir!

        // El JSON se convirtió bien en el DTO: comprobamos qué recibió el service
        ArgumentCaptor<RegistroUsuarioRequest> capturador = ArgumentCaptor.forClass(RegistroUsuarioRequest.class);
        verify(usuarioService).registrarUsuario(capturador.capture());
        assertThat(capturador.getValue().email()).isEqualTo(EMAIL);
        assertThat(capturador.getValue().nombre()).isEqualTo("Ana");
    }

    /**
     * CASO DE ERROR: datos que no cumplen las validaciones del DTO → 400 con el
     * detalle de cada campo. El service NO se llama: @Valid corta antes.
     */
    @Test
    @DisplayName("POST /registro: datos no válidos → 400 con los errores de cada campo")
    void registrarUsuario_devuelve400_siLosDatosNoSonValidos() throws Exception {

        // ---------- GIVEN ----------
        // Tres errores a propósito: nombre vacío, email sin formato y contraseña corta.
        String json = """
                {
                  "nombre": "",
                  "apellidos": "López García",
                  "email": "esto-no-es-un-email",
                  "password": "123"
                }
                """;

        // ---------- WHEN + THEN ----------
        // Los mensajes son los que escribimos en las anotaciones de RegistroUsuarioRequest,
        // y el campo "errores" lo añade nuestro ManejadorGlobalExcepciones.
        mockMvc.perform(post("/api/auth/registro")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isBadRequest())                                // 400
                .andExpect(jsonPath("$.title").value("Datos no válidos"))
                .andExpect(jsonPath("$.errores.nombre").value("El nombre es obligatorio"))
                .andExpect(jsonPath("$.errores.email").value("El email no tiene un formato válido"))
                .andExpect(jsonPath("$.errores.password")
                        .value("La contraseña debe tener entre 8 y 72 caracteres"));

        // Con datos no válidos, la petición NO llega al service
        verifyNoInteractions(usuarioService);
    }

    /**
     * CASO DE ERROR: el email ya está registrado → 409 Conflict en formato ProblemDetail.
     */
    @Test
    @DisplayName("POST /registro: email repetido → 409 con ProblemDetail")
    void registrarUsuario_devuelve409_siElEmailYaExiste() throws Exception {

        // ---------- GIVEN ----------
        String json = """
                {
                  "nombre": "Ana",
                  "apellidos": "López García",
                  "email": "ana@mail.com",
                  "password": "secreta123"
                }
                """;

        // thenThrow → en lugar de devolver algo, el mock LANZA esta excepción,
        // igual que haría el service real si el email existiera.
        when(usuarioService.registrarUsuario(any(RegistroUsuarioRequest.class)))
                .thenThrow(new EmailYaRegistradoException(EMAIL));

        // ---------- WHEN + THEN ----------
        mockMvc.perform(post("/api/auth/registro")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isConflict())                                  // 409
                // Content-Type estándar de los errores ProblemDetail (RFC 9457)
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Email ya registrado"))
                .andExpect(jsonPath("$.status").value(409));
    }

    /**
     * CASO DE ERROR: el cuerpo no es un JSON válido (falta cerrar la llave y el valor)
     * → 400 "JSON mal formado".
     */
    @Test
    @DisplayName("POST /registro: JSON mal formado → 400")
    void registrarUsuario_devuelve400_siElJsonEstaMalFormado() throws Exception {

        // ---------- GIVEN ----------
        String jsonRoto = "{ \"nombre\": \"Ana\", \"email\": ";

        // ---------- WHEN + THEN ----------
        mockMvc.perform(post("/api/auth/registro")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonRoto))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("JSON mal formado"));

        verifyNoInteractions(usuarioService);
    }

    // =====================================================================
    //  POST /api/auth/login
    // =====================================================================

    /**
     * CASO BUENO: credenciales correctas → 200 con el token.
     */
    @Test
    @DisplayName("POST /login: credenciales correctas → 200 con el token")
    void iniciarSesion_devuelve200ConToken_siLasCredencialesSonCorrectas() throws Exception {

        // ---------- GIVEN ----------
        String json = """
                {
                  "email": "ana@mail.com",
                  "password": "secreta123"
                }
                """;

        // Simulamos lo que devuelve el AuthenticationManager cuando el login es correcto:
        // un usuario YA autenticado, con sus roles.
        //   authenticated(usuario, credenciales, roles)
        //   credenciales = null → tras autenticar, la contraseña ya no se guarda
        Authentication usuarioAutenticado = UsernamePasswordAuthenticationToken.authenticated(
                EMAIL, null, List.of(new SimpleGrantedAuthority("ROLE_USER")));

        when(authenticationManager.authenticate(any(Authentication.class))).thenReturn(usuarioAutenticado);
        when(tokenService.generarToken(usuarioAutenticado))
                .thenReturn(new TokenResponse("token-de-prueba", "Bearer", 3600L));

        // ---------- WHEN + THEN ----------
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isOk())                                        // 200
                .andExpect(jsonPath("$.token").value("token-de-prueba"))
                .andExpect(jsonPath("$.tipo").value("Bearer"))
                .andExpect(jsonPath("$.expiraEnSegundos").value(3600));

        // Comprobamos que el controller le pasó al AuthenticationManager
        // el email y la contraseña que venían en el JSON.
        ArgumentCaptor<Authentication> capturador = ArgumentCaptor.forClass(Authentication.class);
        verify(authenticationManager).authenticate(capturador.capture());
        assertThat(capturador.getValue().getName()).isEqualTo(EMAIL);           // getName() → el email
        assertThat(capturador.getValue().getCredentials()).isEqualTo(PASSWORD); // getCredentials() → la contraseña
    }

    /**
     * CASO DE ERROR: credenciales incorrectas → 401 "Credenciales incorrectas".
     * No se genera ningún token.
     */
    @Test
    @DisplayName("POST /login: credenciales incorrectas → 401 Credenciales incorrectas")
    void iniciarSesion_devuelve401_siLasCredencialesSonIncorrectas() throws Exception {

        // ---------- GIVEN ----------
        String json = """
                {
                  "email": "ana@mail.com",
                  "password": "otraClave"
                }
                """;

        // Lo mismo que hace el AuthenticationManager real cuando la contraseña no coincide
        when(authenticationManager.authenticate(any(Authentication.class)))
                .thenThrow(new BadCredentialsException("Bad credentials"));

        // ---------- WHEN + THEN ----------
        // Debe ganar el @ExceptionHandler más concreto (BadCredentialsException),
        // no el general de AuthenticationException ("No autenticado").
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isUnauthorized())                              // 401
                .andExpect(jsonPath("$.title").value("Credenciales incorrectas"))
                .andExpect(jsonPath("$.detail").value("Email o contraseña incorrectos"));

        // Si el login falla, no se genera ningún token
        verifyNoInteractions(tokenService);
    }
}