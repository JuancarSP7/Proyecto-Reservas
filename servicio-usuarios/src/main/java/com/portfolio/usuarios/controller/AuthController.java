package com.portfolio.usuarios.controller;

import com.portfolio.usuarios.dto.LoginRequest;
import com.portfolio.usuarios.dto.RegistroUsuarioRequest;
import com.portfolio.usuarios.dto.TokenResponse;
import com.portfolio.usuarios.dto.UsuarioResponse;
import com.portfolio.usuarios.security.TokenService;
import com.portfolio.usuarios.service.UsuarioService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;

/**
 * Endpoints PÚBLICOS de autenticación: registro y login.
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

    // El "comprobador de credenciales" que configuramos en SecurityConfig (paso 1.6)
    private final AuthenticationManager authenticationManager;

    // El que fabrica y firma los tokens
    private final TokenService tokenService;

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

    /**
     * Inicia sesión y devuelve un token JWT.
     *
     * POST http://localhost:8081/api/auth/login   (público, sin token)
     * Cuerpo: { "email": "luis@mail.com", "password": "secreta123" }
     *
     * Respuestas:
     *   200 OK           → { "token": "eyJ...", "tipo": "Bearer", "expiraEnSegundos": 3600 }
     *   400 Bad Request  → faltan datos o el email no tiene formato válido
     *   401 Unauthorized → email o contraseña incorrectos
     */
    @PostMapping("/login")
    public ResponseEntity<TokenResponse> iniciarSesion(@Valid @RequestBody LoginRequest datos) {

        // 1. Comprobamos las credenciales.
        //    unauthenticated(...) crea una "solicitud de autenticación" con el email y la contraseña.
        //    authenticate(...) la comprueba: busca al usuario y compara las contraseñas con BCrypt.
        //    Si algo falla, lanza BadCredentialsException (la convierte en 401 el manejador global)
        //    y la ejecución NO sigue a la línea siguiente.
        Authentication autenticacion = authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(datos.email(), datos.password()));

        // 2. Si llegamos aquí, las credenciales son correctas: generamos el token
        return ResponseEntity.ok(tokenService.generarToken(autenticacion));
    }
}