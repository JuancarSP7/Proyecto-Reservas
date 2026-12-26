package com.portfolio.reservas.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpHeaders;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerExceptionResolver;

/**
 * Gestiona los errores de seguridad que se producen en la CADENA DE FILTROS,
 * es decir, ANTES de que la petición llegue a un controller:
 *
 *   · 401 → no hay token, o es falso, ha caducado o no lo emitió servicio-usuarios
 *           (AuthenticationEntryPoint)
 *   · 403 → el token es válido, pero el usuario no tiene el rol necesario
 *           (AccessDeniedHandler)
 *
 * PROBLEMA QUE RESUELVE:
 * ManejadorGlobalExcepciones (@RestControllerAdvice) solo atrapa los errores que
 * ocurren DENTRO de los controllers. Estos ocurren antes, en los filtros de
 * Spring Security, así que por defecto salían con el cuerpo vacío.
 *
 * SOLUCIÓN:
 * En lugar de construir aquí el JSON a mano, le "pasamos" la excepción al mismo
 * mecanismo que usa Spring MVC con los errores de los controllers. Así acaba en
 * ManejadorGlobalExcepciones y TODOS los errores de la API se construyen en un único
 * sitio y con el mismo formato (ProblemDetail).
 *
 * Es la misma clase que en servicio-usuarios: los dos servicios responden a los
 * errores de seguridad exactamente igual.
 */
// @Component → Spring crea un objeto de esta clase al arrancar,
// para poder inyectarlo en SecurityConfig.
@Component
public class ManejadorErroresSeguridad implements AuthenticationEntryPoint, AccessDeniedHandler {

    /**
     * HandlerExceptionResolver es el componente de Spring MVC que, cuando un controller
     * lanza una excepción, busca qué método @ExceptionHandler debe tratarla
     * (los de ManejadorGlobalExcepciones) y escribe su respuesta.
     */
    private final HandlerExceptionResolver resolutorDeExcepciones;

    /**
     * Constructor escrito a mano (sin @RequiredArgsConstructor de Lombok).
     *
     * En Spring existen VARIOS objetos de tipo HandlerExceptionResolver, así que hay
     * que decirle cuál queremos. @Qualifier("handlerExceptionResolver") elige el
     * principal, el que reúne a todos los demás (incluido el que usa nuestros
     * @ExceptionHandler).
     *
     * Lombok no copiaría el @Qualifier al constructor que genera, por eso aquí
     * lo escribimos nosotros.
     */
    public ManejadorErroresSeguridad(
            @Qualifier("handlerExceptionResolver") HandlerExceptionResolver resolutorDeExcepciones) {
        this.resolutorDeExcepciones = resolutorDeExcepciones;
    }

    /**
     * 401: Spring Security llama a este método cuando la petición necesita
     * autenticación y no la tiene (sin token, token falso, caducado o de otro emisor).
     */
    @Override
    public void commence(HttpServletRequest peticion,
                         HttpServletResponse respuesta,
                         AuthenticationException excepcion) {

        // Cabecera estándar en las respuestas 401: indica al cliente QUÉ tipo de
        // autenticación espera esta API (un token "Bearer").
        respuesta.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");

        // Reenviamos la excepción a ManejadorGlobalExcepciones.
        // El tercer parámetro (null) es el "controller que falló": aquí no hay
        // ninguno, porque la petición no llegó a ningún controller.
        resolutorDeExcepciones.resolveException(peticion, respuesta, null, excepcion);
    }

    /**
     * 403: Spring Security llama a este método cuando el usuario SÍ está autenticado
     * (su token es válido) pero no tiene permiso para esa ruta.
     * Ejemplo (más adelante): un ROLE_USER intentando crear horarios de clases,
     * que exigirá ROLE_ADMIN.
     */
    @Override
    public void handle(HttpServletRequest peticion,
                       HttpServletResponse respuesta,
                       AccessDeniedException excepcion) {

        resolutorDeExcepciones.resolveException(peticion, respuesta, null, excepcion);
    }
}