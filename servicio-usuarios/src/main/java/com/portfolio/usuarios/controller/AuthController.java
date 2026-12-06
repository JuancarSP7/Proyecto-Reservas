package com.portfolio.usuarios.controller;

import com.portfolio.usuarios.dto.RegistroUsuarioRequest;
import com.portfolio.usuarios.dto.UsuarioResponse;
import com.portfolio.usuarios.service.UsuarioService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;

/**
 * Endpoints PÚBLICOS de autenticación: registro y (en el paso 1.7) login.
 *
 * Los separamos de UsuarioController porque tienen otra naturaleza:
 *   · /api/auth/**     → públicos, para conseguir una cuenta o un token
 *   · /api/usuarios/** → protegidos, necesitan un token válido
 * Así, en SecurityConfig, las reglas son más fáciles de leer.
 */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final UsuarioService usuarioService;

    /**
     * Registra un usuario nuevo con el rol ROLE_USER.
     *
     * POST http://localhost:8081/api/auth/registro   (público, sin token)
     *
     * Respuestas:
     *   201 Created     → usuario creado (sin contraseña)
     *   400 Bad Request → datos no válidos
     *   409 Conflict    → el email ya está registrado
     */
    @PostMapping("/registro")
    public ResponseEntity<UsuarioResponse> registrarUsuario(@Valid @RequestBody RegistroUsuarioRequest datos) {
        UsuarioResponse usuarioCreado = usuarioService.registrarUsuario(datos);

        // 201 Created + cabecera Location con la dirección del usuario creado
        URI ubicacion = URI.create("/api/usuarios/" + usuarioCreado.id());
        return ResponseEntity.created(ubicacion).body(usuarioCreado);
    }
}