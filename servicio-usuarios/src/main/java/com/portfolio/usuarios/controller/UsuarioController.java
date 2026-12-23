package com.portfolio.usuarios.controller;

import com.portfolio.usuarios.dto.UsuarioResponse;
import com.portfolio.usuarios.service.UsuarioService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoints PROTEGIDOS de los usuarios: todos necesitan un token JWT válido
 * en la cabecera "Authorization: Bearer <token>".
 *
 * Los endpoints públicos (registro y login) están en AuthController.
 * Las reglas de quién puede usar cada endpoint están en SecurityConfig.
 *
 * El controller es la "puerta de entrada" del microservicio:
 *   1. Recibe la petición HTTP.
 *   2. Llama al service, que es quien aplica las reglas de negocio.
 *   3. Devuelve la respuesta con el código HTTP adecuado.
 * No contiene lógica de negocio ni accede a la base de datos.
 */

// @RestController → atiende peticiones HTTP y convierte lo que devuelve a JSON
@RestController

// @RequestMapping → todos los endpoints de esta clase empiezan por /api/usuarios
@RequestMapping("/api/usuarios")

// @RequiredArgsConstructor (Lombok) → constructor con los campos "final" para inyectar el service
@RequiredArgsConstructor
public class UsuarioController {

    // Dependemos de la INTERFAZ; Spring inyecta UsuarioServiceImpl
    private final UsuarioService usuarioService;

    /**
     * Devuelve los datos del usuario que hace la petición (el dueño del token).
     *
     * GET http://localhost:8081/api/usuarios/me
     * Acceso: cualquier usuario con un token válido (configurado en SecurityConfig).
     *
     * El usuario NO indica quién es en la URL: se saca del token, que ya viene firmado
     * y comprobado. Así nadie puede consultar los datos de otro cambiando la URL.
     *
     * Respuestas:
     *   200 OK           → datos del usuario autenticado
     *   401 Unauthorized → sin token, o token falso o caducado
     */
    @GetMapping("/me")
    public ResponseEntity<UsuarioResponse> obtenerMisDatos(

            // @AuthenticationPrincipal → Spring nos pasa el usuario autenticado de esta petición.
            // Como autenticamos con JWT, lo que recibimos es el propio token (Jwt), ya validado
            // por el JwtDecoder de SecurityConfig. De él podemos leer sus "claims":
            //   jwt.getSubject()                  → "sub": el email
            //   jwt.getClaim("usuarioId")         → el id del usuario
            //   jwt.getClaimAsStringList("roles") → sus roles
            @AuthenticationPrincipal Jwt jwt) {

        // El "subject" (sub) del token es el email del usuario (lo pusimos así en TokenService)
        String email = jwt.getSubject();

        return ResponseEntity.ok(usuarioService.buscarPorEmail(email));
    }

    /**
     * Devuelve los datos de cualquier usuario por su id.
     *
     * GET http://localhost:8081/api/usuarios/1
     * Acceso: solo ROLE_ADMIN (configurado en SecurityConfig).
     *
     * Respuestas:
     *   200 OK           → datos del usuario
     *   401 Unauthorized → sin token, o token falso o caducado
     *   403 Forbidden    → el token es válido, pero el usuario no es ADMIN
     *   404 Not Found    → no existe ningún usuario con ese id
     */
    // @GetMapping → atiende peticiones GET. {id} es una parte variable de la ruta.
    // Spring MVC da prioridad a las rutas fijas ("/me") sobre las variables ("/{id}"),
    // así que /api/usuarios/me nunca se interpreta como id = "me".
    @GetMapping("/{id}")
    public ResponseEntity<UsuarioResponse> buscarPorId(

            // @PathVariable → toma el valor de {id} de la URL: /api/usuarios/7 → id = 7
            @PathVariable Long id) {

        // ResponseEntity.ok(...) → responde 200 OK con los datos en el cuerpo
        return ResponseEntity.ok(usuarioService.buscarPorId(id));
    }
}