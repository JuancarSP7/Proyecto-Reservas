package com.portfolio.usuarios.dto;

import java.time.LocalDateTime;
import java.util.Set;

/**
 * Datos de un usuario que devolvemos al cliente (Postman o Angular).
 *
 * Es un record: solo transporta datos y no se puede modificar una vez creado.
 * IMPORTANTE: no incluye la contraseña.
 * La conversión desde la entidad Usuario la hace UsuarioMapper.
 */
public record UsuarioResponse(
        Long id,
        String nombre,
        String apellidos,
        String email,
        boolean activo,
        LocalDateTime fechaRegistro,
        Set<String> roles      // solo los nombres: ["ROLE_USER"]
) {
}