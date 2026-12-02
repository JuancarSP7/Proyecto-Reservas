package com.portfolio.usuarios.mapper;

import com.portfolio.usuarios.dto.UsuarioResponse;
import com.portfolio.usuarios.entity.Rol;
import com.portfolio.usuarios.entity.Usuario;
import org.springframework.stereotype.Component;

import java.util.Set;
import java.util.stream.Collectors;

/**
 * Convierte objetos entre la capa de base de datos (entidades) y la capa de la API (DTOs).
 *
 * Tener la conversión en una clase aparte cumple el principio de "una responsabilidad
 * por clase": el DTO solo transporta datos, el service solo aplica reglas de negocio
 * y el mapper solo convierte.
 */

// @Component → marca la clase como un componente de Spring (un "bean").
// Spring crea un único objeto de esta clase y lo inyecta donde se necesite
// (en este caso, en UsuarioServiceImpl).
// Es la anotación genérica: @Service, @Repository y @Controller son variantes
// de @Component con un nombre más específico para cada capa.
@Component
public class UsuarioMapper {

    /**
     * Convierte una entidad Usuario en el DTO de respuesta.
     * No copia la contraseña: nunca debe salir del servicio.
     *
     * @param usuario la entidad leída de la base de datos
     * @return los datos del usuario listos para devolver en la API
     */
    public UsuarioResponse aResponse(Usuario usuario) {

        // De Set<Rol> a Set<String>, quedándonos solo con el nombre de cada rol:
        //   stream()            → recorre los roles uno a uno
        //   map(Rol::getNombre) → de cada Rol se queda con su nombre ("ROLE_USER")
        //   collect(toSet())    → lo junta todo en un Set<String>
        Set<String> nombresRoles = usuario.getRoles().stream()
                .map(Rol::getNombre)
                .collect(Collectors.toSet());

        return new UsuarioResponse(
                usuario.getId(),
                usuario.getNombre(),
                usuario.getApellidos(),
                usuario.getEmail(),
                usuario.isActivo(),          // en los boolean, Lombok genera isActivo()
                usuario.getFechaRegistro(),
                nombresRoles
        );
    }
}