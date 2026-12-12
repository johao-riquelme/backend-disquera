package cl.thereyesrecords.disquera.config;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;

import cl.thereyesrecords.disquera.model.Usuario;
import cl.thereyesrecords.disquera.repository.UsuarioRepository;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class JwtCuentaActivaTest {

    private final UsuarioRepository repositorio =
            mock(UsuarioRepository.class);

    private final JwtConfig configuracion =
            new JwtConfig();

    private Usuario prepararUsuario(
            String rol,
            boolean activo) {

        Usuario usuario = mock(Usuario.class);

        when(usuario.getRol()).thenReturn(rol);

        when(usuario.getActivo()).thenReturn(activo);

        when(usuario.getCorreo())
            .thenReturn("prueba@example.com");

        when(repositorio.findById(8L))
            .thenReturn(Optional.of(usuario));

        return usuario;
    }

    private Jwt crearJwt(String rol) {

        return Jwt.withTokenValue("token-de-prueba")
            .header("alg", "HS256")
            .subject("prueba@example.com")
            .claim("usuarioId", 8L)
            .claim("roles", List.of(rol))
            .claim("versionSesion", 0L)
            .build();
    }

    @Test
    void permiteAdministradorActivo() {

        prepararUsuario("admin", true);

        var autenticacion = configuracion
            .jwtAuthenticationConverter(repositorio)
            .convert(crearJwt("ADMIN"));

        assertNotNull(autenticacion);

        assertTrue(
            autenticacion.getAuthorities()
                .stream()
                .anyMatch(a ->
                    a.getAuthority().equals("ROLE_ADMIN")
                )
        );
    }

    @Test
    void permiteClienteActivo() {

        prepararUsuario("cliente", true);

        var autenticacion = configuracion
            .jwtAuthenticationConverter(repositorio)
            .convert(crearJwt("CLIENTE"));

        assertNotNull(autenticacion);

        assertTrue(
            autenticacion.getAuthorities()
                .stream()
                .anyMatch(a ->
                    a.getAuthority().equals("ROLE_CLIENTE")
                )
        );
    }

    @Test
    void rechazaUsuarioDesactivado() {

        prepararUsuario("cliente", false);

        assertThrows(
            InvalidBearerTokenException.class,
            () -> configuracion
                .jwtAuthenticationConverter(repositorio)
                .convert(crearJwt("CLIENTE"))
        );
    }

    @Test
    void rechazaPermisosAnteriores() {

        prepararUsuario("cliente", true);

        assertThrows(
            InvalidBearerTokenException.class,
            () -> configuracion
                .jwtAuthenticationConverter(repositorio)
                .convert(crearJwt("ADMIN"))
        );
    }

    @Test
    void rechazaUsuarioInexistente() {

        when(repositorio.findById(8L))
            .thenReturn(Optional.empty());

        assertThrows(
            InvalidBearerTokenException.class,
            () -> configuracion
                .jwtAuthenticationConverter(repositorio)
                .convert(crearJwt("CLIENTE"))
        );
    }

    @Test
    void rechazaCorreoModificado() {

        Usuario usuario =
            prepararUsuario("cliente", true);

        when(usuario.getCorreo())
            .thenReturn("otro@example.com");

        assertThrows(
            InvalidBearerTokenException.class,
            () -> configuracion
                .jwtAuthenticationConverter(repositorio)
                .convert(crearJwt("CLIENTE"))
        );
    }

    @Test
    void rechazaTokenSinIdentificador() {

        Jwt jwt = Jwt.withTokenValue("token-de-prueba")
            .header("alg", "HS256")
            .subject("prueba@example.com")
            .claim("roles", List.of("CLIENTE"))
            .build();

        assertThrows(
            InvalidBearerTokenException.class,
            () -> configuracion
                .jwtAuthenticationConverter(repositorio)
                .convert(jwt)
        );
    }

    @Test
    void rechazaVersionSesionAnterior() {

        Usuario usuario =
            prepararUsuario("cliente", true);

        when(usuario.getVersionSesion()).thenReturn(1L);

        assertThrows(
            InvalidBearerTokenException.class,
            () -> configuracion
                .jwtAuthenticationConverter(repositorio)
                .convert(crearJwt("CLIENTE"))
        );
    }

    @Test
    void rechazaTokenSinVersionSesion() {

        prepararUsuario("cliente", true);

        Jwt jwt = Jwt.withTokenValue("token-de-prueba")
            .header("alg", "HS256")
            .subject("prueba@example.com")
            .claim("usuarioId", 8L)
            .claim("roles", List.of("CLIENTE"))
            .build();

        assertThrows(
            InvalidBearerTokenException.class,
            () -> configuracion
                .jwtAuthenticationConverter(repositorio)
                .convert(jwt)
        );
    }
}
