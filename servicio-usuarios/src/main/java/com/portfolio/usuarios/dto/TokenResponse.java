package com.portfolio.usuarios.dto;

/**
 * Respuesta de un login correcto:
 * { "token": "eyJhbGciOi...", "tipo": "Bearer", "expiraEnSegundos": 3600 }
 *
 * @param token            el token JWT firmado. El cliente debe guardarlo y enviarlo en
 *                         cada petición en la cabecera:  Authorization: Bearer <token>
 * @param tipo             siempre "Bearer": indica al cliente cómo debe enviar el token
 * @param expiraEnSegundos cuánto dura el token. Pasado ese tiempo, hay que hacer login otra vez
 */
public record TokenResponse(String token, String tipo, long expiraEnSegundos) {
}