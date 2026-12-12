package cl.thereyesrecords.disquera.config;

import java.util.Base64;
import java.util.List;
import java.time.Instant;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;

import org.springframework.security.oauth2.jose.jws.MacAlgorithm;

import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import java.util.Locale;

import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;

import cl.thereyesrecords.disquera.model.Usuario;
import cl.thereyesrecords.disquera.repository.UsuarioRepository;

@Configuration
public class JwtConfig {

    @Value("${jwt.secret}")
    private String jwtSecret;

    @Value("${jwt.issuer}")
    private String issuer;

    @Value("${jwt.audience}")
    private String audience;

    @Bean
    public SecretKey jwtSecretKey() {

        byte[] keyBytes = Base64.getDecoder()
                .decode(jwtSecret);

        if (keyBytes.length < 32) {
            throw new IllegalArgumentException(
                "La clave JWT debe tener al menos 256 bits"
            );
        }

        return new SecretKeySpec(
            keyBytes,
            "HmacSHA256"
        );
    }

    @Bean
    public JwtEncoder jwtEncoder(SecretKey secretKey) {

        return NimbusJwtEncoder
                .withSecretKey(secretKey)
                .algorithm(MacAlgorithm.HS256)
                .build();
    }

    @Bean
    public JwtDecoder jwtDecoder(SecretKey secretKey) {

        NimbusJwtDecoder decoder = NimbusJwtDecoder
                .withSecretKey(secretKey)
                .macAlgorithm(MacAlgorithm.HS256)
                .build();

        OAuth2TokenValidator<Jwt> issuerValidator =
                JwtValidators.createDefaultWithIssuer(issuer);

        OAuth2TokenValidator<Jwt> audienceValidator =
                new JwtClaimValidator<List<String>>(
                    "aud",
                    aud -> aud != null && aud.contains(audience)
                );

        OAuth2TokenValidator<Jwt> expirationValidator =
                new JwtClaimValidator<Instant>(
                    "exp",
                    expiration -> expiration != null
                );

        decoder.setJwtValidator(
            new DelegatingOAuth2TokenValidator<>(
                issuerValidator,
                audienceValidator,
                expirationValidator
            )
        );

        return decoder;
    }

    @Bean
    public JwtAuthenticationConverter jwtAuthenticationConverter(
            UsuarioRepository usuarioRepository) {

        JwtAuthenticationConverter converter =
                new JwtAuthenticationConverter();

        converter.setJwtGrantedAuthoritiesConverter(jwt -> {

            Object identificador = jwt.getClaims().get("usuarioId");

            if (!(identificador instanceof Number id)) {

                throw new InvalidBearerTokenException(
                    "Identificador de usuario invalido"
                );
            }

            Usuario usuario = usuarioRepository
                .findById(id.longValue())
                .orElseThrow(() ->
                    new InvalidBearerTokenException(
                        "Usuario no disponible"
                    )
                );

            if (!Boolean.TRUE.equals(usuario.getActivo())) {

                throw new InvalidBearerTokenException(
                    "Usuario desactivado"
                );
            }

            if (jwt.getSubject() == null ||
                usuario.getCorreo() == null ||
                !usuario.getCorreo().equalsIgnoreCase(jwt.getSubject())) {

                throw new InvalidBearerTokenException(
                    "Identidad del usuario modificada"
                );
            }

            String rol = usuario.getRol() == null
                ? ""
                : usuario.getRol().trim().toUpperCase(Locale.ROOT);

            if (!List.of("ADMIN", "CLIENTE", "VENDEDOR").contains(rol)) {

                throw new InvalidBearerTokenException(
                    "Rol de usuario no valido"
                );
            }

            if (!List.of(rol).equals(
                    jwt.getClaimAsStringList("roles"))) {

                throw new InvalidBearerTokenException(
                    "Los permisos del usuario han cambiado"
                );
            }

            Object version = jwt.getClaims().get("versionSesion");

            if (!(version instanceof Number numeroVersion)
                    || numeroVersion.longValue()
                        != usuario.getVersionSesion()) {

                throw new InvalidBearerTokenException(
                    "La sesion ha sido invalidada"
                );
            }

            return List.of(
                new SimpleGrantedAuthority("ROLE_" + rol)
            );

        });

        return converter;
    }
}
