package com.portfolio.usuarios.service;

import com.portfolio.usuarios.dto.RegistroUsuarioRequest;
import com.portfolio.usuarios.dto.UsuarioResponse;

/**
 * Operaciones de negocio disponibles sobre los usuarios.
 *
 * Es una INTERFAZ: define QUÉ se puede hacer, pero no CÓMO.
 * El "cómo" está en UsuarioServiceImpl.
 *
 * El controller dependerá de esta interfaz, no de la implementación.
 * Así, si mañana cambia la implementación, el controller no se entera
 * (principio de "depender de abstracciones", la D de SOLID).
 */
public interface UsuarioService {

    /**
     * Registra un usuario nuevo con el rol ROLE_USER.
     *
     * @param datos los datos que envía el cliente
     * @return el usuario creado (sin contraseña)
     * @throws com.portfolio.usuarios.exception.EmailYaRegistradoException si el email ya está en uso
     */
    UsuarioResponse registrarUsuario(RegistroUsuarioRequest datos);

    /**
     * Busca un usuario por su id.
     *
     * @param id identificador del usuario
     * @return los datos del usuario
     * @throws com.portfolio.usuarios.exception.RecursoNoEncontradoException si no existe
     */
    UsuarioResponse buscarPorId(Long id);
}