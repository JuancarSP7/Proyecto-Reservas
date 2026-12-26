package com.portfolio.reservas.exception;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Convierte las excepciones de la aplicación en respuestas HTTP claras.
 *
 * Todas las respuestas de error usan ProblemDetail (RFC 9457), el formato estándar
 * para errores en APIs REST, igual que en servicio-usuarios. Ejemplo:
 * {
 *   "type": "about:blank",
 *   "title": "No autenticado",
 *   "status": 401,
 *   "detail": "Necesitas un token válido para acceder a este recurso"
 * }
 *
 * Los métodos están ordenados por código HTTP: 400, 401, 403...
 * Según vayamos creando las reglas de negocio de las reservas, iremos añadiendo
 * aquí sus errores (404 no encontrado, 409 franja llena, reserva duplicada...).
 *
 * NOTA: de forma normal, esta clase solo atraparía las excepciones que se lanzan
 * DENTRO de un controller (o del service al que llama). Los 401/403 de la cadena de
 * filtros de seguridad ocurren ANTES de llegar al controller; para que también acaben
 * aquí, la clase ManejadorErroresSeguridad (paquete security) se los reenvía.
 */

// @RestControllerAdvice → esta clase "vigila" a TODOS los controllers.
// Cuando un controller (o el service al que llama) lanza una excepción,
// Spring busca aquí un método @ExceptionHandler que sepa manejarla.
@RestControllerAdvice
public class ManejadorGlobalExcepciones {

    // =====================================================================
    //  400 BAD REQUEST → la petición está mal formada o los datos no son válidos
    // =====================================================================

    /**
     * 400 Bad Request → los datos no cumplen las validaciones del DTO (@NotNull, @Positive...).
     * Devuelve, campo por campo, qué está mal.
     */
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

    /**
     * 400 Bad Request → un parámetro de la URL tiene un valor que no se puede convertir
     * al tipo que espera el controller.
     *
     * Ejemplo: GET /api/actividades?tipo=NATACION
     * El controller espera un TipoActividad (CLASE, USO_LIBRE o ALQUILER), y "NATACION"
     * no es ninguno de ellos, así que Spring lanza MethodArgumentTypeMismatchException.
     * También pasaría con un id que no es un número: /api/franjas/abc
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ProblemDetail manejarParametroNoValido(MethodArgumentTypeMismatchException ex) {
        // ex.getName()  → el nombre del parámetro ("tipo")
        // ex.getValue() → el valor que ha llegado ("NATACION")
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST,
                "El valor '" + ex.getValue() + "' no es válido para el parámetro '" + ex.getName() + "'");
        problema.setTitle("Parámetro no válido");
        return problema;
    }

    // =====================================================================
    //  401 UNAUTHORIZED → "no sé quién eres"
    // =====================================================================

    /**
     * 401 Unauthorized → la petición necesita un token y no lo trae, o el token
     * es falso (firma incorrecta), está mal formado, ha caducado o no lo emitió
     * servicio-usuarios.
     *
     * Llega desde ManejadorErroresSeguridad (la cadena de filtros de Spring Security).
     */
    @ExceptionHandler(AuthenticationException.class)
    public ProblemDetail manejarNoAutenticado(AuthenticationException ex) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(
                HttpStatus.UNAUTHORIZED, "Necesitas un token válido para acceder a este recurso");
        problema.setTitle("No autenticado");
        return problema;
    }

    // =====================================================================
    //  403 FORBIDDEN → "sé quién eres, pero no puedes hacer esto"
    // =====================================================================

    /**
     * 403 Forbidden → el usuario SÍ está autenticado (su token es válido),
     * pero no tiene el rol que exige la ruta.
     *
     * Llega desde ManejadorErroresSeguridad (la cadena de filtros de Spring Security).
     *
     * OJO con el import: es org.springframework.security.access.AccessDeniedException.
     * Existe otra clase con el mismo nombre en java.nio.file (para errores de ficheros)
     * que NO tiene nada que ver.
     */
    @ExceptionHandler(AccessDeniedException.class)
    public ProblemDetail manejarAccesoDenegado(AccessDeniedException ex) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(
                HttpStatus.FORBIDDEN, "No tienes permiso para acceder a este recurso");
        problema.setTitle("Acceso denegado");
        return problema;
    }
}