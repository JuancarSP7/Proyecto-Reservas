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
import com.portfolio.usuarios.service.UsuarioService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Implementación de UsuarioService: aquí está el CÓMO de cada operación.
 *
 * Flujo: controller → service (interfaz) → ESTA CLASE → repository → base de datos
 */

// @Service → componente de lógica de negocio. Spring crea un objeto de esta clase
// y lo inyecta en quien pida un UsuarioService (la interfaz).
// Como solo hay una clase que implementa UsuarioService, Spring sabe que es esta.
@Service

// @RequiredArgsConstructor (Lombok) → genera el constructor con los campos "final".
// Spring lo usa para inyectar las dependencias (no hace falta @Autowired).
@RequiredArgsConstructor

// "implements UsuarioService" → esta clase se compromete a programar
// todos los métodos que declara la interfaz.
public class UsuarioServiceImpl implements UsuarioService {

    private static final String ROL_POR_DEFECTO = "ROLE_USER";

    // Dependencias que Spring nos pasa por el constructor
    private final UsuarioRepository usuarioRepository;
    private final RolRepository rolRepository;
    private final PasswordEncoder passwordEncoder;
    private final UsuarioMapper usuarioMapper;

    // @Override → indica que este método implementa uno de la interfaz.
    // Si el nombre o los parámetros no coincidieran, el compilador daría error.
    //
    // @Transactional → todo el método es UNA sola operación en la base de datos:
    // si algo falla a mitad, se deshace todo.
    @Override
    @Transactional
    public UsuarioResponse registrarUsuario(RegistroUsuarioRequest datos) {

        // Guardamos el email en minúsculas y sin espacios: "Ana@Mail.com " → "ana@mail.com"
        String email = datos.email().trim().toLowerCase();

        // Regla 1: el email no puede estar repetido
        if (usuarioRepository.existsByEmail(email)) {
            throw new EmailYaRegistradoException(email);
        }

        // Regla 2: todo usuario nuevo recibe el rol ROLE_USER.
        // Si no existiera en la base de datos sería un fallo de configuración.
        Rol rolUsuario = rolRepository.findByNombre(ROL_POR_DEFECTO)
                .orElseThrow(() -> new IllegalStateException(
                        "No existe el rol " + ROL_POR_DEFECTO + " en la base de datos"));

        // Creamos la entidad con los datos recibidos
        Usuario usuario = new Usuario();
        usuario.setNombre(datos.nombre().trim());
        usuario.setApellidos(datos.apellidos().trim());
        usuario.setEmail(email);

        // Regla 3: la contraseña se guarda SIEMPRE cifrada con BCrypt
        usuario.setPassword(passwordEncoder.encode(datos.password()));

        // Al guardar, JPA insertará también la fila en la tabla intermedia usuario_roles
        usuario.getRoles().add(rolUsuario);

        // save() hace el INSERT y devuelve el usuario con su id generado
        Usuario usuarioGuardado = usuarioRepository.save(usuario);

        // El mapper convierte la entidad en el DTO de respuesta (sin contraseña)
        return usuarioMapper.aResponse(usuarioGuardado);
    }

    // readOnly = true → avisa de que solo se leen datos; la base de datos puede optimizarlo
    @Override
    @Transactional(readOnly = true)
    public UsuarioResponse buscarPorId(Long id) {
        Usuario usuario = usuarioRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException(
                        "No existe ningún usuario con id " + id));

        return usuarioMapper.aResponse(usuario);
    }

    /**
     * Busca un usuario por su email (lo usa el endpoint /api/usuarios/me).
     *
     * Aunque el email venga de un token válido, el usuario podría haberse borrado
     * después de hacer login (el token sigue siendo válido hasta que caduca).
     * Por eso comprobamos que existe y, si no, lanzamos RecursoNoEncontradoException (→ 404).
     */
    @Override
    @Transactional(readOnly = true)
    public UsuarioResponse buscarPorEmail(String email) {
        Usuario usuario = usuarioRepository.findByEmail(email)
                .orElseThrow(() -> new RecursoNoEncontradoException(
                        "No existe ningún usuario con el email " + email));

        return usuarioMapper.aResponse(usuario);
    }
}