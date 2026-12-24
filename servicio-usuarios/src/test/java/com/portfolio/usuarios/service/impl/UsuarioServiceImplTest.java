package com.portfolio.usuarios.service.impl;

import com.portfolio.usuarios.dto.RegistroUsuarioRequest;
import com.portfolio.usuarios.dto.UsuarioResponse;
import com.portfolio.usuarios.entity.Rol;
import com.portfolio.usuarios.entity.Usuario;
import com.portfolio.usuarios.exception.EmailYaRegistradoException;
import com.portfolio.usuarios.exception.RecursoNoEncontradoException;
import com.portfolio.usuarios.mapper.UsuarioMapper;
import com.portfolio.usuarios.repository.RolRepository;
import com.portfolio.usuarios.repository.UsuarioRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.Set;

// "import static" → permite usar los métodos sin escribir el nombre de su clase:
// assertThat(...) en lugar de Assertions.assertThat(...)
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * TESTS UNITARIOS de UsuarioServiceImpl.
 *
 * "Unitario" = probamos UNA sola clase, aislada de todo lo demás:
 *   · NO se arranca Spring (por eso son muy rápidos: milisegundos).
 *   · NO hay base de datos.
 *   · Las dependencias del service (repositorios, PasswordEncoder, mapper) se
 *     sustituyen por MOCKS: objetos "de mentira" creados por Mockito, a los que
 *     les decimos qué deben devolver en cada test.
 *
 * Así, si un test falla, sabemos que el fallo está en la LÓGICA del service,
 * y no en la base de datos, en la configuración o en otra clase.
 *
 * Cada test sigue el esquema GIVEN / WHEN / THEN:
 *   GIVEN (dado que...) → preparamos los datos y le decimos a los mocks qué devolver
 *   WHEN  (cuando...)   → llamamos al método que queremos probar
 *   THEN  (entonces...) → comprobamos el resultado
 *
 * Librerías (vienen en los starters de test del pom.xml):
 *   · JUnit 5  → @Test, ejecutar los tests y mostrar los resultados
 *   · Mockito  → crear los mocks (@Mock), programarlos (when) y vigilarlos (verify)
 *   · AssertJ  → comprobaciones legibles: assertThat(x).isEqualTo(y)
 */

// @ExtendWith(MockitoExtension.class) → activa Mockito en esta clase de test:
// antes de CADA test crea mocks nuevos para los campos @Mock y los inyecta en el
// campo @InjectMocks. Así cada test empieza "limpio", sin lo que hizo el anterior.
//
// Además, Mockito trabaja en modo "estricto": si programamos un mock (when...)
// y el service no llega a usarlo, el test falla avisando de que sobra.
// Esto nos obliga a preparar SOLO lo necesario en cada test.
@ExtendWith(MockitoExtension.class)
class UsuarioServiceImplTest {

    // =====================================================================
    //  MOCKS (las dependencias "de mentira") Y LA CLASE QUE PROBAMOS
    // =====================================================================

    // @Mock → Mockito crea un objeto falso que implementa la interfaz/clase.
    // Por defecto, todos sus métodos devuelven valores "vacíos"
    // (null, false, 0, Optional.empty()...) hasta que les digamos otra cosa con when().
    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private RolRepository rolRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private UsuarioMapper usuarioMapper;

    // @InjectMocks → Mockito crea un UsuarioServiceImpl DE VERDAD y le pasa por el
    // constructor los 4 mocks de arriba (el constructor que genera @RequiredArgsConstructor).
    // Es lo mismo que haría Spring, pero con las dependencias falsas.
    @InjectMocks
    private UsuarioServiceImpl usuarioService;

    // =====================================================================
    //  DATOS DE PRUEBA
    // =====================================================================

    // Constantes que se repiten en varios tests. Así, si hay que cambiar un dato,
    // se cambia en un solo sitio.
    private static final Long ID_USUARIO = 1L;
    private static final String EMAIL = "ana@mail.com";
    private static final String PASSWORD = "secreta123";

    // Un texto cualquiera que "simula" el resultado de BCrypt.
    // En un test unitario no ciframos de verdad: el PasswordEncoder es un mock.
    private static final String PASSWORD_CIFRADA = "$2a$10$contraseñaCifradaDePrueba";

    /**
     * Crea el rol ROLE_USER, como si viniera de la base de datos.
     */
    private Rol crearRolUsuario() {
        Rol rol = new Rol();
        rol.setId(1L);
        rol.setNombre("ROLE_USER");
        return rol;
    }

    /**
     * Crea un usuario ya guardado (con id), como si viniera de la base de datos.
     */
    private Usuario crearUsuarioGuardado() {
        Usuario usuario = new Usuario();
        usuario.setId(ID_USUARIO);
        usuario.setNombre("Ana");
        usuario.setApellidos("López García");
        usuario.setEmail(EMAIL);
        usuario.setPassword(PASSWORD_CIFRADA);
        usuario.getRoles().add(crearRolUsuario());
        return usuario;
    }

    /**
     * Crea el DTO de respuesta que "devolverá" el mapper falso.
     * El orden de los datos es el del record UsuarioResponse:
     * id, nombre, apellidos, email, activo, fechaRegistro, roles.
     */
    private UsuarioResponse crearRespuesta() {
        return new UsuarioResponse(
                ID_USUARIO,
                "Ana",
                "López García",
                EMAIL,
                true,
                LocalDateTime.of(2026, 12, 5, 12, 0),
                Set.of("ROLE_USER"));
    }

    // =====================================================================
    //  registrarUsuario()
    // =====================================================================

    /**
     * CASO BUENO: comprueba las 3 reglas de negocio del registro:
     *   1. El email se guarda normalizado (sin espacios y en minúsculas).
     *   2. La contraseña se guarda CIFRADA, nunca tal cual.
     *   3. El usuario recibe el rol ROLE_USER.
     */
    // @Test → marca el método como un test: JUnit lo ejecutará.
    // @DisplayName → nombre legible que aparece en el informe de resultados de IntelliJ.
    @Test
    @DisplayName("registrarUsuario: guarda el usuario con el email normalizado, la contraseña cifrada y ROLE_USER")
    void registrarUsuario_guardaUsuarioConEmailNormalizadoPasswordCifradaYRolUser() {

        // ---------- GIVEN ----------
        // Datos "sucios" a propósito (espacios y mayúsculas), para comprobar que el
        // service los limpia. El orden es el del record: nombre, apellidos, email, password.
        RegistroUsuarioRequest datos = new RegistroUsuarioRequest(
                "  Ana ", " López García ", "  Ana@Mail.com ", PASSWORD);

        Rol rolUsuario = crearRolUsuario();
        UsuarioResponse respuestaEsperada = crearRespuesta();

        // when(...).thenReturn(...) → "programamos" los mocks:
        // "cuando te pregunten si existe ana@mail.com, responde false".
        // OJO: el email que esperamos es el YA NORMALIZADO. Si el service no lo
        // normalizara, preguntaría por "  Ana@Mail.com " y Mockito (en modo estricto)
        // haría fallar el test avisando de que los argumentos no coinciden.
        when(usuarioRepository.existsByEmail(EMAIL)).thenReturn(false);
        when(rolRepository.findByNombre("ROLE_USER")).thenReturn(Optional.of(rolUsuario));
        when(passwordEncoder.encode(PASSWORD)).thenReturn(PASSWORD_CIFRADA);

        // thenAnswer → en lugar de devolver un valor fijo, ejecuta este código.
        // Simulamos lo que hace la base de datos al guardar: ponerle un id al usuario
        // y devolverlo. any(Usuario.class) → "con cualquier Usuario que te pasen".
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(invocacion -> {
            Usuario usuarioRecibido = invocacion.getArgument(0);
            usuarioRecibido.setId(ID_USUARIO);
            return usuarioRecibido;
        });

        when(usuarioMapper.aResponse(any(Usuario.class))).thenReturn(respuestaEsperada);

        // ---------- WHEN ----------
        UsuarioResponse resultado = usuarioService.registrarUsuario(datos);

        // ---------- THEN ----------
        // 1. El service devuelve lo que le da el mapper
        assertThat(resultado).isEqualTo(respuestaEsperada);

        // 2. Comprobamos QUÉ usuario se le pasó a save().
        // ArgumentCaptor → "captura" el objeto que el service le pasó al mock,
        // para poder revisarlo después. Es la forma de ver "por dentro" qué se iba
        // a guardar en la base de datos.
        // verify(mock).metodo(...) → comprueba que ese método SE LLAMÓ (una vez).
        ArgumentCaptor<Usuario> capturador = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarioRepository).save(capturador.capture());
        Usuario usuarioGuardado = capturador.getValue();

        // Regla: nombre y apellidos sin espacios sobrantes
        assertThat(usuarioGuardado.getNombre()).isEqualTo("Ana");
        assertThat(usuarioGuardado.getApellidos()).isEqualTo("López García");

        // Regla 1: email normalizado
        assertThat(usuarioGuardado.getEmail()).isEqualTo(EMAIL);

        // Regla 2: contraseña cifrada, NUNCA la original
        assertThat(usuarioGuardado.getPassword())
                .isEqualTo(PASSWORD_CIFRADA)
                .isNotEqualTo(PASSWORD);

        // Regla 3: tiene exactamente un rol, ROLE_USER
        assertThat(usuarioGuardado.getRoles()).containsExactly(rolUsuario);

        // Y se crea activo
        assertThat(usuarioGuardado.isActivo()).isTrue();
    }

    /**
     * CASO DE ERROR: el email ya está registrado.
     * Debe lanzar EmailYaRegistradoException (→ 409) y NO guardar nada.
     */
    @Test
    @DisplayName("registrarUsuario: lanza EmailYaRegistradoException si el email ya existe")
    void registrarUsuario_lanzaExcepcion_siElEmailYaExiste() {

        // ---------- GIVEN ----------
        RegistroUsuarioRequest datos = new RegistroUsuarioRequest(
                "Ana", "López García", EMAIL, PASSWORD);

        // Solo programamos lo que el service va a usar: como el email existe,
        // se detiene aquí y no llega a buscar el rol ni a cifrar la contraseña.
        when(usuarioRepository.existsByEmail(EMAIL)).thenReturn(true);

        // ---------- WHEN + THEN ----------
        // assertThatThrownBy → ejecuta el código de la lambda y comprueba que
        // lanza la excepción indicada (si NO la lanza, el test falla).
        assertThatThrownBy(() -> usuarioService.registrarUsuario(datos))
                .isInstanceOf(EmailYaRegistradoException.class)
                .hasMessageContaining(EMAIL);

        // never() → comprueba que save() NO se llamó: no se guardó nada.
        verify(usuarioRepository, never()).save(any());

        // verifyNoInteractions → comprueba que estos mocks NO se usaron en absoluto:
        // ni se buscó el rol, ni se cifró la contraseña, ni se mapeó nada.
        verifyNoInteractions(rolRepository, passwordEncoder, usuarioMapper);
    }

    /**
     * CASO DE ERROR: el rol ROLE_USER no existe en la base de datos.
     * Sería un fallo de configuración (por ejemplo, que no se ejecutara la migración V1).
     * Debe lanzar IllegalStateException y NO guardar nada.
     */
    @Test
    @DisplayName("registrarUsuario: lanza IllegalStateException si no existe el rol ROLE_USER")
    void registrarUsuario_lanzaExcepcion_siNoExisteElRolPorDefecto() {

        // ---------- GIVEN ----------
        RegistroUsuarioRequest datos = new RegistroUsuarioRequest(
                "Ana", "López García", EMAIL, PASSWORD);

        when(usuarioRepository.existsByEmail(EMAIL)).thenReturn(false);

        // Optional.empty() → "no se ha encontrado el rol"
        when(rolRepository.findByNombre("ROLE_USER")).thenReturn(Optional.empty());

        // ---------- WHEN + THEN ----------
        assertThatThrownBy(() -> usuarioService.registrarUsuario(datos))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("ROLE_USER");

        verify(usuarioRepository, never()).save(any());
    }

    // =====================================================================
    //  buscarPorId()
    // =====================================================================

    /**
     * CASO BUENO: el usuario existe → devuelve sus datos convertidos a DTO.
     */
    @Test
    @DisplayName("buscarPorId: devuelve el usuario si existe")
    void buscarPorId_devuelveUsuario_siExiste() {

        // ---------- GIVEN ----------
        Usuario usuario = crearUsuarioGuardado();
        UsuarioResponse respuestaEsperada = crearRespuesta();

        when(usuarioRepository.findById(ID_USUARIO)).thenReturn(Optional.of(usuario));
        when(usuarioMapper.aResponse(usuario)).thenReturn(respuestaEsperada);

        // ---------- WHEN ----------
        UsuarioResponse resultado = usuarioService.buscarPorId(ID_USUARIO);

        // ---------- THEN ----------
        assertThat(resultado).isEqualTo(respuestaEsperada);
    }

    /**
     * CASO DE ERROR: no existe ningún usuario con ese id.
     * Debe lanzar RecursoNoEncontradoException (→ 404).
     */
    @Test
    @DisplayName("buscarPorId: lanza RecursoNoEncontradoException si no existe")
    void buscarPorId_lanzaExcepcion_siNoExiste() {

        // ---------- GIVEN ----------
        Long idInexistente = 99L;
        when(usuarioRepository.findById(idInexistente)).thenReturn(Optional.empty());

        // ---------- WHEN + THEN ----------
        // hasMessage → comprueba el mensaje EXACTO de la excepción.
        assertThatThrownBy(() -> usuarioService.buscarPorId(idInexistente))
                .isInstanceOf(RecursoNoEncontradoException.class)
                .hasMessage("No existe ningún usuario con id 99");

        // Si no hay usuario, no hay nada que convertir: el mapper no se usa.
        verifyNoInteractions(usuarioMapper);
    }

    // =====================================================================
    //  buscarPorEmail()
    // =====================================================================

    /**
     * CASO BUENO: el usuario existe → devuelve sus datos convertidos a DTO.
     * (Es lo que usa el endpoint GET /api/usuarios/me con el email del token.)
     */
    @Test
    @DisplayName("buscarPorEmail: devuelve el usuario si existe")
    void buscarPorEmail_devuelveUsuario_siExiste() {

        // ---------- GIVEN ----------
        Usuario usuario = crearUsuarioGuardado();
        UsuarioResponse respuestaEsperada = crearRespuesta();

        when(usuarioRepository.findByEmail(EMAIL)).thenReturn(Optional.of(usuario));
        when(usuarioMapper.aResponse(usuario)).thenReturn(respuestaEsperada);

        // ---------- WHEN ----------
        UsuarioResponse resultado = usuarioService.buscarPorEmail(EMAIL);

        // ---------- THEN ----------
        assertThat(resultado).isEqualTo(respuestaEsperada);
    }

    /**
     * CASO DE ERROR: no existe ningún usuario con ese email.
     * Puede pasar si el usuario se borró después de hacer login: su token sigue
     * siendo válido hasta que caduca, pero ya no está en la base de datos.
     * Debe lanzar RecursoNoEncontradoException (→ 404).
     */
    @Test
    @DisplayName("buscarPorEmail: lanza RecursoNoEncontradoException si no existe")
    void buscarPorEmail_lanzaExcepcion_siNoExiste() {

        // ---------- GIVEN ----------
        String emailInexistente = "nadie@mail.com";
        when(usuarioRepository.findByEmail(emailInexistente)).thenReturn(Optional.empty());

        // ---------- WHEN + THEN ----------
        assertThatThrownBy(() -> usuarioService.buscarPorEmail(emailInexistente))
                .isInstanceOf(RecursoNoEncontradoException.class)
                .hasMessage("No existe ningún usuario con el email nadie@mail.com");

        verifyNoInteractions(usuarioMapper);
    }
}