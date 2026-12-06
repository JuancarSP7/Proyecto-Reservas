package com.portfolio.usuarios.controller;

import com.portfolio.usuarios.dto.UsuarioResponse;
import com.portfolio.usuarios.service.UsuarioService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;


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
     * Devuelve los datos de un usuario.
     *
     * GET http://localhost:8081/api/usuarios/1
     *
     * Respuestas:
     *   200 OK           → datos del usuario
     *   401 Unauthorized → sin token, o token falso o caducado
     *   403 Forbidden    → el token es válido, pero el usuario no es ADMIN
     *   404 Not Found    → no existe ningún usuario con ese id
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