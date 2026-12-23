package com.portfolio.usuarios.exception;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.core.AuthenticationException;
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
 *   "instance": "/api/auth/registro"
 * }
 *
 * Los métodos están ordenados por código HTTP: 400, 401, 403, 404, 409.
 *
 * NOTA: de forma normal, esta clase solo atraparía las excepciones que se lanzan
 * DENTRO de un controller (o del service al que llama). Los 401/403 de la cadena de
 * filtros de seguridad (petición sin token, token falso o rol insuficiente) ocurren
 * ANTES de llegar al controller. Para que también acaben aquí, la clase
 * ManejadorErroresSeguridad (paquete security) se los reenvía. Así TODOS los errores
 * de la API se construyen en este único sitio y con el mismo formato.
 */

// @RestControllerAdvice → esta clase "vigila" a TODOS los controllers.
// Cuando un controller (o el service al que llama) lanza una excepción,
// Spring busca aquí un método @ExceptionHandler que sepa manejarla.
// Así no hay que poner try/catch en cada endpoint.
@RestControllerAdvice
public class ManejadorGlobalExcepciones {

    // =====================================================================
    //  400 BAD REQUEST → la petición está mal formada o los datos no son válidos
    // =====================================================================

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

    // =====================================================================
    //  401 UNAUTHORIZED → "no sé quién eres"
    // =====================================================================

    /**
     * 401 Unauthorized → email o contraseña incorrectos en el login.
     *
     * La lanza el AuthenticationManager (en AuthController.iniciarSesion) cuando
     * las credenciales no son correctas.
     *
     * El mensaje es el MISMO tanto si el email no existe como si la contraseña está mal.
     * Así nadie puede averiguar qué emails están registrados probando en el login.
     */
    @ExceptionHandler(BadCredentialsException.class)
    public ProblemDetail manejarCredencialesIncorrectas(BadCredentialsException ex) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(
                HttpStatus.UNAUTHORIZED, "Email o contraseña incorrectos");
        problema.setTitle("Credenciales incorrectas");
        return problema;
    }

    /**
     * 401 Unauthorized → la petición necesita un token y no lo trae, o el token
     * es falso (firma incorrecta), está mal formado o ha caducado.
     *
     * Llega desde ManejadorErroresSeguridad, es decir, desde la cadena de filtros
     * de Spring Security, no desde un controller.
     *
     * AuthenticationException es la excepción "madre" de todas las de autenticación.
     * BadCredentialsException (método de arriba) y DisabledException (sección 403)
     * son "hijas" suyas, pero NO se mezclan: cuando hay varios @ExceptionHandler
     * posibles, Spring siempre elige el MÁS CONCRETO. Por eso el login con contraseña
     * incorrecta sigue respondiendo "Email o contraseña incorrectos", y una cuenta
     * desactivada sigue dando 403. Este método solo recoge el resto de casos.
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
     * 403 Forbidden → las credenciales son correctas, pero la cuenta está desactivada
     * (campo activo = false en la tabla usuarios).
     *
     * La lanza el AuthenticationManager porque en UsuarioDetallesService marcamos
     * el usuario como disabled cuando no está activo.
     */
    @ExceptionHandler(DisabledException.class)
    public ProblemDetail manejarCuentaDesactivada(DisabledException ex) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(
                HttpStatus.FORBIDDEN, "La cuenta está desactivada");
        problema.setTitle("Cuenta desactivada");
        return problema;
    }

    /**
     * 403 Forbidden → el usuario SÍ está autenticado (su token es válido),
     * pero no tiene el rol que exige la ruta.
     * Ejemplo: Luis (ROLE_USER) pidiendo GET /api/usuarios/{id}, que exige ROLE_ADMIN.
     *
     * Llega desde ManejadorErroresSeguridad (cadena de filtros de Spring Security).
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

    // =====================================================================
    //  404 NOT FOUND → lo que se busca no existe
    // =====================================================================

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

    // =====================================================================
    //  409 CONFLICT → la operación choca con el estado actual de los datos
    // =====================================================================

    /**
     * 409 Conflict → el email ya está registrado.
     */
    @ExceptionHandler(EmailYaRegistradoException.class)
    public ProblemDetail manejarEmailYaRegistrado(EmailYaRegistradoException ex) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
        problema.setTitle("Email ya registrado");
        return problema;
    }
}