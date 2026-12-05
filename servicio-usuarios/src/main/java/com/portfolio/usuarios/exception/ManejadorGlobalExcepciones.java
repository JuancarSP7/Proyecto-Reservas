package com.portfolio.usuarios.exception;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Convierte las excepciones de la aplicación en respuestas HTTP claras.
 *
 * Todas las respuestas de error usan ProblemDetail, el formato estándar
 * para errores en APIs REST. Ejemplo:
 * {
 *   "type": "about:blank",
 *   "title": "Email ya registrado",
 *   "status": 409,
 *   "detail": "Ya existe un usuario registrado con el email: ana@mail.com",
 *   "instance": "/api/usuarios/registro"
 * }
 */

// @RestControllerAdvice → esta clase "vigila" a TODOS los controllers.
// Cuando un controller (o el service al que llama) lanza una excepción,
// Spring busca aquí un método @ExceptionHandler que sepa manejarla.
// Así no hay que poner try/catch en cada endpoint.
@RestControllerAdvice
public class ManejadorGlobalExcepciones {

    /**
     * 404 Not Found → se busca algo que no existe.
     */
    // @ExceptionHandler → indica qué excepción maneja este método
    @ExceptionHandler(RecursoNoEncontradoException.class)
    public ProblemDetail manejarRecursoNoEncontrado(RecursoNoEncontradoException ex) {
        // forStatusAndDetail → crea el ProblemDetail con el código HTTP y el mensaje de la excepción
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
        problema.setTitle("Recurso no encontrado");
        return problema;
    }

    /**
     * 409 Conflict → el email ya está registrado.
     */
    @ExceptionHandler(EmailYaRegistradoException.class)
    public ProblemDetail manejarEmailYaRegistrado(EmailYaRegistradoException ex) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
        problema.setTitle("Email ya registrado");
        return problema;
    }

    /**
     * 400 Bad Request → los datos no cumplen las validaciones del DTO (@NotBlank, @Email...).
     * Devuelve, campo por campo, qué está mal.
     */
    // MethodArgumentNotValidException → la lanza Spring cuando falla un @Valid
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail manejarDatosNoValidos(MethodArgumentNotValidException ex) {

        // Recogemos los errores como "campo → mensaje".
        // LinkedHashMap → mantiene el orden en que se añaden.
        Map<String, String> errores = new LinkedHashMap<>();
        ex.getBindingResult().getFieldErrors()
                .forEach(error -> errores.put(error.getField(), error.getDefaultMessage()));

        ProblemDetail problema = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST, "Los datos enviados no son válidos");
        problema.setTitle("Datos no válidos");

        // setProperty → añade un campo extra al JSON de respuesta: "errores": { ... }
        problema.setProperty("errores", errores);
        return problema;
    }

    /**
     * 400 Bad Request → el cuerpo de la petición no es un JSON válido
     * (falta una llave, una coma, comillas...).
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ProblemDetail manejarJsonMalFormado(HttpMessageNotReadableException ex) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST, "El cuerpo de la petición no es un JSON válido");
        problema.setTitle("JSON mal formado");
        return problema;
    }
}