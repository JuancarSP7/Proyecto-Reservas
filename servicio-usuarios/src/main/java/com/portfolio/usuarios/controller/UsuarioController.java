package com.portfolio.usuarios.controller;

import com.portfolio.usuarios.dto.RegistroUsuarioRequest;
import com.portfolio.usuarios.dto.UsuarioResponse;
import com.portfolio.usuarios.service.UsuarioService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;

/**
 * Endpoints REST de los usuarios.
 *
 * El controller es la "puerta de entrada" del microservicio:
 *   1. Recibe la petición HTTP y convierte el JSON en un DTO.
 *   2. Valida los datos (@Valid).
 *   3. Llama al service, que es quien aplica las reglas de negocio.
 *   4. Devuelve la respuesta con el código HTTP adecuado.
 * No contiene lógica de negocio ni accede a la base de datos.
 */

// @RestController → esta clase atiende peticiones HTTP y lo que devuelven sus métodos
// se convierte automáticamente a JSON (es @Controller + @ResponseBody).
@RestController

// @RequestMapping → prefijo común de todas las rutas de esta clase.
// Todos los endpoints empezarán por /api/usuarios
@RequestMapping("/api/usuarios")

// @RequiredArgsConstructor (Lombok) → constructor con los campos "final",
// que Spring usa para inyectar el service.
@RequiredArgsConstructor
public class UsuarioController {

    // Dependemos de la INTERFAZ, no de UsuarioServiceImpl.
    // Spring inyecta automáticamente la única clase que la implementa.
    private final UsuarioService usuarioService;

    /**
     * Registra un usuario nuevo.
     *
     * POST http://localhost:8081/api/usuarios/registro
     * Cuerpo (JSON): { "nombre": "...", "apellidos": "...", "email": "...", "password": "..." }
     *
     * Respuestas:
     *   201 Created  → usuario creado (devuelve sus datos, sin contraseña)
     *   400 Bad Request → datos no válidos
     *   409 Conflict → el email ya está registrado
     */
    // @PostMapping → este método atiende peticiones POST (crear) en /api/usuarios/registro
    @PostMapping("/registro")
    public ResponseEntity<UsuarioResponse> registrarUsuario(

            // @RequestBody → convierte el JSON del cuerpo de la petición en un RegistroUsuarioRequest.
            // @Valid       → antes de entrar al método, comprueba las anotaciones del DTO
            //                (@NotBlank, @Email, @Size...). Si algo falla, lanza una excepción
            //                que convierte en 400 nuestro manejador global de errores.
            @Valid @RequestBody RegistroUsuarioRequest datos) {

        UsuarioResponse usuarioCreado = usuarioService.registrarUsuario(datos);

        // Buena práctica REST: al crear algo se responde 201 Created y, en la cabecera
        // "Location", la dirección donde se puede consultar lo que se acaba de crear.
        URI ubicacion = URI.create("/api/usuarios/" + usuarioCreado.id());

        // ResponseEntity → permite elegir el código HTTP, las cabeceras y el cuerpo de la respuesta
        return ResponseEntity.created(ubicacion).body(usuarioCreado);
    }

    /**
     * Devuelve los datos de un usuario.
     *
     * GET http://localhost:8081/api/usuarios/1
     *
     * Respuestas:
     *   200 OK        → datos del usuario
     *   404 Not Found → no existe ningún usuario con ese id
     */
    // @GetMapping → atiende peticiones GET (consultar). {id} es una parte variable de la ruta.
    @GetMapping("/{id}")
    public ResponseEntity<UsuarioResponse> buscarPorId(

            // @PathVariable → toma el valor de {id} de la URL: /api/usuarios/7 → id = 7
            @PathVariable Long id) {

        // ResponseEntity.ok(...) → responde 200 OK con los datos en el cuerpo
        return ResponseEntity.ok(usuarioService.buscarPorId(id));
    }
}