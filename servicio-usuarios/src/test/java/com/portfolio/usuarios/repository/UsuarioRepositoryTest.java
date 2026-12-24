package com.portfolio.usuarios.repository;

import com.portfolio.usuarios.TestcontainersConfiguration;
import com.portfolio.usuarios.entity.Rol;
import com.portfolio.usuarios.entity.Usuario;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * TESTS DE INTEGRACIÓN de los repositorios (UsuarioRepository y RolRepository)
 * contra una base de datos PostgreSQL REAL, creada por Testcontainers.
 *
 * ¿Qué comprueban que no comprobaban los tests anteriores?
 * En UsuarioServiceImplTest los repositorios eran MOCKS: les decíamos qué devolver.
 * Aquí son los de verdad, así que comprobamos que:
 *   · Flyway crea las tablas y los roles al arrancar.
 *   · Las consultas que Spring genera a partir del nombre de los métodos
 *     (findByEmail, existsByEmail, findByNombre) funcionan en PostgreSQL.
 *   · La relación N:M guarda y lee bien la tabla intermedia usuario_roles.
 *   · Las restricciones de la base de datos (UNIQUE del email) se cumplen.
 *
 * Los tests se prueban juntos en una sola clase porque, para guardar un usuario,
 * necesitamos su rol: los dos repositorios trabajan siempre unidos.
 */

// @DataJpaTest → arranca SOLO la capa de datos de Spring: entidades, repositorios,
// Hibernate y Flyway. No arranca controllers, services ni seguridad.
//
// IMPORTANTE: cada test se ejecuta dentro de una transacción que se DESHACE
// (rollback) al terminar. Lo que guarda un test desaparece al acabar, así que
// cada test empieza con la base de datos tal como la deja Flyway (solo los 3 roles).
@DataJpaTest

// El PostgreSQL de usar y tirar de Testcontainers (el mismo que usa
// ServicioUsuariosApplicationTests).
@Import(TestcontainersConfiguration.class)

// Perfil "test": no usa la base de datos de desarrollo ni el .env.
@ActiveProfiles("test")
class UsuarioRepositoryTest {

    // =====================================================================
    //  LO QUE PROBAMOS (esta vez, los repositorios DE VERDAD)
    // =====================================================================

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private RolRepository rolRepository;

    // EntityManager → el objeto de JPA que gestiona las entidades.
    // Lo usamos para "obligar" a Hibernate a escribir en la base de datos (flush)
    // y a olvidar lo que tiene en memoria (clear). Así, al buscar después,
    // los datos se leen REALMENTE de PostgreSQL y no de la memoria de Hibernate.
    @Autowired
    private EntityManager entityManager;

    // =====================================================================
    //  MÉTODOS DE AYUDA
    // =====================================================================

    /**
     * Crea un usuario con el rol ROLE_USER, SIN guardarlo todavía.
     * El rol lo sacamos de la base de datos: lo ha creado la migración V1 de Flyway.
     */
    private Usuario crearUsuario(String email) {
        Rol rolUsuario = rolRepository.findByNombre("ROLE_USER").orElseThrow();

        Usuario usuario = new Usuario();
        usuario.setNombre("Ana");
        usuario.setApellidos("López García");
        usuario.setEmail(email);
        // En la base de datos la contraseña siempre va cifrada; aquí basta un texto
        // con forma de BCrypt (no estamos probando el cifrado).
        usuario.setPassword("$2a$10$contraseñaCifradaDePrueba");
        usuario.getRoles().add(rolUsuario);
        return usuario;
    }

    /**
     * Escribe en la base de datos todo lo pendiente (flush) y vacía la memoria
     * de Hibernate (clear). Después de esto, cualquier búsqueda lanza una
     * consulta SQL real a PostgreSQL.
     */
    private void sincronizarConLaBaseDeDatos() {
        entityManager.flush();
        entityManager.clear();
    }

    // =====================================================================
    //  RolRepository + Flyway
    // =====================================================================

    /**
     * La migración V1 de Flyway debe haber creado los 3 roles de la aplicación.
     */
    @Test
    @DisplayName("Flyway crea los 3 roles al arrancar")
    void flyway_creaLosTresRoles() {

        // ---------- WHEN ----------
        List<Rol> roles = rolRepository.findAll();

        // ---------- THEN ----------
        // extracting(Rol::getNombre) → de cada Rol se queda con su nombre.
        // containsExactlyInAnyOrder → estos 3 exactamente, en cualquier orden.
        assertThat(roles)
                .extracting(Rol::getNombre)
                .containsExactlyInAnyOrder("ROLE_USER", "ROLE_MONITOR", "ROLE_ADMIN");
    }

    /**
     * findByNombre encuentra un rol que existe y devuelve vacío si no existe.
     */
    @Test
    @DisplayName("findByNombre: encuentra ROLE_USER y no encuentra un rol inventado")
    void findByNombre_encuentraLosRolesQueExisten() {

        // ---------- WHEN ----------
        Optional<Rol> rolQueExiste = rolRepository.findByNombre("ROLE_USER");
        Optional<Rol> rolQueNoExiste = rolRepository.findByNombre("ROLE_INVENTADO");

        // ---------- THEN ----------
        assertThat(rolQueExiste).isPresent();
        assertThat(rolQueExiste.get().getId()).isNotNull();
        assertThat(rolQueNoExiste).isEmpty();
    }

    // =====================================================================
    //  UsuarioRepository
    // =====================================================================

    /**
     * Al guardar un usuario:
     *   · PostgreSQL le asigna un id (BIGSERIAL).
     *   · @PrePersist rellena la fecha de registro.
     *   · Se inserta la fila en la tabla intermedia usuario_roles.
     * Y después findByEmail lo encuentra con su rol.
     */
    @Test
    @DisplayName("save + findByEmail: guarda el usuario con su id, su fecha de registro y su rol")
    void guardarYBuscarPorEmail_conservaTodosLosDatos() {

        // ---------- GIVEN ----------
        Usuario usuario = crearUsuario("ana@mail.com");

        // ---------- WHEN ----------
        Usuario guardado = usuarioRepository.save(usuario);
        sincronizarConLaBaseDeDatos();   // INSERT real en PostgreSQL y memoria limpia

        Optional<Usuario> encontrado = usuarioRepository.findByEmail("ana@mail.com");

        // ---------- THEN ----------
        // El id lo genera la base de datos al guardar
        assertThat(guardado.getId()).isNotNull();

        assertThat(encontrado).isPresent();
        Usuario usuarioLeido = encontrado.get();

        assertThat(usuarioLeido.getNombre()).isEqualTo("Ana");
        assertThat(usuarioLeido.isActivo()).isTrue();

        // @PrePersist puso la fecha antes del INSERT
        assertThat(usuarioLeido.getFechaRegistro()).isNotNull();

        // El rol se ha leído a través de la tabla intermedia usuario_roles
        assertThat(usuarioLeido.getRoles())
                .extracting(Rol::getNombre)
                .containsExactly("ROLE_USER");
    }

    /**
     * findByEmail devuelve un Optional vacío si el email no existe.
     */
    @Test
    @DisplayName("findByEmail: devuelve vacío si el email no existe")
    void findByEmail_devuelveVacio_siNoExiste() {

        // ---------- WHEN ----------
        Optional<Usuario> resultado = usuarioRepository.findByEmail("nadie@mail.com");

        // ---------- THEN ----------
        assertThat(resultado).isEmpty();
    }

    /**
     * existsByEmail responde true si el email está registrado y false si no.
     * Es el método que usa el service para impedir registros duplicados.
     */
    @Test
    @DisplayName("existsByEmail: true si el email está registrado y false si no")
    void existsByEmail_compruebaSiElEmailEstaRegistrado() {

        // ---------- GIVEN ----------
        usuarioRepository.save(crearUsuario("ana@mail.com"));
        sincronizarConLaBaseDeDatos();

        // ---------- WHEN + THEN ----------
        assertThat(usuarioRepository.existsByEmail("ana@mail.com")).isTrue();
        assertThat(usuarioRepository.existsByEmail("otro@mail.com")).isFalse();
    }

    /**
     * La columna email es UNIQUE (migración V1). Aunque alguien se saltara
     * la comprobación del service, la BASE DE DATOS no permite dos usuarios
     * con el mismo email. Es la última línea de defensa.
     */
    @Test
    @DisplayName("La base de datos no permite dos usuarios con el mismo email (UNIQUE)")
    void guardar_lanzaExcepcion_siElEmailEstaRepetido() {

        // ---------- GIVEN ----------
        usuarioRepository.saveAndFlush(crearUsuario("ana@mail.com"));

        // ---------- WHEN + THEN ----------
        // saveAndFlush → guarda y escribe en la base de datos EN ESE MOMENTO.
        // Con save() a secas, el INSERT podría retrasarse y el error no saltaría aquí.
        //
        // PostgreSQL rechaza el INSERT por la restricción UNIQUE, y Spring traduce
        // ese error a DataIntegrityViolationException ("se ha violado una regla
        // de integridad de los datos").
        assertThatThrownBy(() -> usuarioRepository.saveAndFlush(crearUsuario("ana@mail.com")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}