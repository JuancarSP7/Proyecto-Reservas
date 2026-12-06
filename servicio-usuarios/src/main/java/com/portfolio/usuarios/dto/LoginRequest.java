package com.portfolio.usuarios.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/**
 * Datos que envía el cliente para iniciar sesión:
 * { "email": "luis@mail.com", "password": "secreta123" }
 *
 * Solo se valida que vengan rellenos y que el email tenga formato correcto.
 * Si el email existe y la contraseña es correcta lo comprueba Spring Security
 * (AuthenticationManager), no estas anotaciones.
 */
public record LoginRequest(

        @NotBlank(message = "El email es obligatorio")
        @Email(message = "El email no tiene un formato válido")
        String email,

        @NotBlank(message = "La contraseña es obligatoria")
        String password
) {
}