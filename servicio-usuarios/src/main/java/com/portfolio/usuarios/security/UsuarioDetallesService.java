package com.portfolio.usuarios.security;

import com.portfolio.usuarios.entity.Usuario;
import com.portfolio.usuarios.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Le explica a Spring Security CÓMO encontrar un usuario en NUESTRA base de datos.
 *
 * Spring Security no sabe dónde guardamos los usuarios, así que define la interfaz
 * UserDetailsService con un único método (loadUserByUsername) y espera que nosotros
 * la implementemos.
 *
 * La usa el AuthenticationManager (configurado en SecurityConfig) durante el login:
 *   1. Llama a loadUserByUsername(email) → nosotros buscamos al usuario en la BD.
 *   2. Compara la contraseña que ha escrito el usuario con la cifrada que devolvemos
 *      (usando BCrypt). Esa comparación la hace Spring, no nosotros.
 */

// @Service → componente de Spring. Al existir un bean de tipo UserDetailsService,
// Spring Security lo usa en lugar de su usuario de prueba por defecto.
@Service

// @RequiredArgsConstructor (Lombok) → constructor para inyectar el repositorio
@RequiredArgsConstructor

// "implements UserDetailsService" → nos comprometemos a programar loadUserByUsername
public class UsuarioDetallesService implements UserDetailsService {

    private final UsuarioRepository usuarioRepository;

    /**
     * Busca al usuario por su email y lo devuelve en el formato que entiende Spring Security.
     *
     * Se llama "loadUserByUsername" porque Spring lo llama "username", pero en nuestra
     * aplicación el identificador del login es el EMAIL.
     *
     * @param email el email que ha escrito el usuario en el login
     * @return los datos que Spring Security necesita: email, contraseña cifrada, roles y si está activo
     * @throws UsernameNotFoundException si no existe ningún usuario con ese email
     */
    // @Override → implementa el método de la interfaz UserDetailsService
    // @Transactional(readOnly = true) → solo lectura; además garantiza que los roles
    //   se cargan dentro de la transacción
    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {

        // Mismo formato que al registrar: sin espacios y en minúsculas
        Usuario usuario = usuarioRepository.findByEmail(email.trim().toLowerCase())
                .orElseThrow(() -> new UsernameNotFoundException(
                        "No existe ningún usuario con el email: " + email));

        // Convertimos nuestros roles (entidad Rol) en "autoridades" de Spring Security.
        // SimpleGrantedAuthority es la forma más sencilla de representar un permiso:
        // un texto como "ROLE_USER" o "ROLE_ADMIN".
        List<SimpleGrantedAuthority> autoridades = usuario.getRoles().stream()
                .map(rol -> new SimpleGrantedAuthority(rol.getNombre()))
                .toList();

        // User es la implementación de UserDetails que trae Spring Security.
        // Con su "builder" (constructor paso a paso) le damos los datos del usuario:
        return User.withUsername(usuario.getEmail())
                .password(usuario.getPassword())   // la contraseña CIFRADA de la BD ($2a$10$...)
                .authorities(autoridades)          // sus roles
                .disabled(!usuario.isActivo())     // si activo = false, el login se rechaza
                .build();
    }
}