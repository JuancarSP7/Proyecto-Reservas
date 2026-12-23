package com.portfolio.usuarios.security;

import com.portfolio.usuarios.config.JwtPropiedades;
import com.portfolio.usuarios.dto.TokenResponse;
import com.portfolio.usuarios.entity.Usuario;
import com.portfolio.usuarios.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * Fabrica y firma los tokens JWT cuando un usuario hace login correctamente.
 *
 * Un token tiene tres partes:  CABECERA.CONTENIDO.FIRMA
 *   · Cabecera  → el algoritmo de firma (HS256)
 *   · Contenido → los "claims": datos del usuario y de la caducidad
 *   · Firma     → calculada con JWT_SECRETO; impide que nadie modifique el contenido
 *
 * El contenido NO está cifrado: cualquiera puede leerlo. Por eso nunca se mete
 * la contraseña ni datos sensibles. Lo que garantiza la firma es que NADIE LO HA CAMBIADO.
 */

// @Service → componente de Spring; lo inyectamos en AuthController
@Service
@RequiredArgsConstructor
public class TokenService {

    private static final String EMISOR = "servicio-usuarios";

    // El "firmador" que configuramos en SecurityConfig (usa JWT_SECRETO)
    private final JwtEncoder jwtEncoder;

    // Para saber cuántos minutos dura el token (seguridad.jwt.expiracion-minutos)
    private final JwtPropiedades propiedades;

    // Para obtener el id del usuario, que también incluimos en el token
    private final UsuarioRepository usuarioRepository;

    /**
     * Genera el token de un usuario que acaba de autenticarse.
     *
     * @param autenticacion el resultado del AuthenticationManager: contiene el email
     *                      (getName) y los roles (getAuthorities) del usuario
     * @return el token firmado, listo para enviar al cliente
     */
    public TokenResponse generarToken(Authentication autenticacion) {

        String email = autenticacion.getName();

        // Buscamos al usuario para incluir su id en el token. Así, el resto de
        // microservicios (por ejemplo, servicio-reservas) sabrán quién es sin
        // tener que preguntar a servicio-usuarios en cada petición.
        Usuario usuario = usuarioRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalStateException("Usuario autenticado no encontrado: " + email));

        // Los roles como lista de textos: ["ROLE_USER", "ROLE_ADMIN"]
        //
        // Nos quedamos SOLO con las autoridades que empiezan por "ROLE_".
        // Spring Security 7 añade también autoridades de "factor de autenticación"
        // (por ejemplo, "FACTOR_PASSWORD" = "se ha identificado con contraseña"),
        // que sirven para la autenticación multifactor, pero NO son roles.
        // Si no las filtráramos, acabarían en el campo "roles" del token.
        List<String> roles = autenticacion.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .filter(autoridad -> autoridad.startsWith("ROLE_"))
                .toList();

        // Momento actual y momento de caducidad
        Instant ahora = Instant.now();
        Instant caducidad = ahora.plus(propiedades.expiracionMinutos(), ChronoUnit.MINUTES);

        // CONTENIDO del token ("claims"). Algunos nombres son estándar en JWT:
        //   iss (issuer)  → quién lo ha emitido
        //   sub (subject) → de quién es el token (aquí, el email)
        //   iat (issued at) → cuándo se creó
        //   exp (expires) → cuándo caduca (el JwtDecoder lo comprueba solo)
        // Y otros los añadimos nosotros: usuarioId y roles.
        JwtClaimsSet contenido = JwtClaimsSet.builder()
                .issuer(EMISOR)
                .subject(email)
                .issuedAt(ahora)
                .expiresAt(caducidad)
                .claim("usuarioId", usuario.getId())
                .claim("roles", roles)
                .build();

        // CABECERA: indicamos el algoritmo HS256 (el mismo que espera el JwtDecoder).
        // Hay que decirlo explícitamente porque, por defecto, Spring usaría RS256.
        JwsHeader cabecera = JwsHeader.with(MacAlgorithm.HS256).build();

        // encode() → monta el token y calcula la FIRMA con JWT_SECRETO
        String token = jwtEncoder.encode(JwtEncoderParameters.from(cabecera, contenido)).getTokenValue();

        return new TokenResponse(token, "Bearer", propiedades.expiracionMinutos() * 60);
    }
}