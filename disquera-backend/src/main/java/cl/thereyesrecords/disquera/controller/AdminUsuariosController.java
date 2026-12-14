package cl.thereyesrecords.disquera.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.server.ResponseStatusException;

import cl.thereyesrecords.disquera.dto.AdminUsuarioDatos;
import cl.thereyesrecords.disquera.service.AdminUsuarioService;
import cl.thereyesrecords.disquera.service.AdminUsuarioService.UsuarioRespuesta;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@RestController
@RequestMapping("/api/v1/admin/usuarios")
@SecurityRequirement(name = "bearerAuth")
public class AdminUsuariosController {

    private final AdminUsuarioService servicio;

    public AdminUsuariosController(
            AdminUsuarioService servicio) {

        this.servicio = servicio;
    }

    public record CrearUsuarioRequest(

        @NotNull
        @Valid
        AdminUsuarioDatos datos,

        @NotBlank
        @Email
        @Size(max = 100)
        String correo,

        @NotBlank
        @Size(min = 8, max = 72)
        String contrasena,

        @NotBlank
        @Size(max = 20)
        String rol

    ) {

        @Override
        public String toString() {
            return "CrearUsuarioRequest[datos protegidos]";
        }
    }

    // Obtener un usuario especifico.

    @GetMapping("/{id}")
    public UsuarioRespuesta obtener(
            @PathVariable Long id) {

        return servicio.obtener(id);
    }

    // Crear un usuario.

    @PostMapping
    public ResponseEntity<UsuarioRespuesta> crear(
            @Valid @RequestBody CrearUsuarioRequest solicitud) {

        UsuarioRespuesta usuario = servicio.crear(
            solicitud.datos(),
            solicitud.correo(),
            solicitud.contrasena(),
            solicitud.rol()
        );

        return ResponseEntity
            .status(HttpStatus.CREATED)
            .body(usuario);
    }

    // Editar un usuario.

    @PutMapping("/{id}")
    public UsuarioRespuesta editar(
            @PathVariable Long id,
            @Valid @RequestBody AdminUsuarioDatos datos) {

        return servicio.editar(id, datos);
    }

    private Long obtenerAdministradorId(Jwt jwt) {

        if (jwt == null ||
            !(jwt.getClaims().get("usuarioId") instanceof Number id)) {

            throw new ResponseStatusException(
                HttpStatus.UNAUTHORIZED,
                "Identidad no valida"
            );
        }

        return id.longValue();
    }

    // Desactivar usuario sin eliminar sus datos.

    @DeleteMapping("/{id}")
    public UsuarioRespuesta desactivar(
            @PathVariable Long id,
            @AuthenticationPrincipal Jwt jwt) {

        return servicio.cambiarEstado(
            id,
            obtenerAdministradorId(jwt),
            false
        );
    }

    // Reactivar usuario.

    @PatchMapping("/{id}/activar")
    public UsuarioRespuesta reactivar(
            @PathVariable Long id,
            @AuthenticationPrincipal Jwt jwt) {

        return servicio.cambiarEstado(
            id,
            obtenerAdministradorId(jwt),
            true
        );
    }

    public record CambiarRolRequest(

        @NotBlank
        @Size(max = 20)
        String rol

    ) {}

    @PatchMapping("/{id}/rol")
    public UsuarioRespuesta cambiarRol(
            @PathVariable Long id,
            @Valid @RequestBody CambiarRolRequest solicitud,
            @AuthenticationPrincipal Jwt jwt) {

        return servicio.cambiarRol(
            id,
            obtenerAdministradorId(jwt),
            solicitud.rol()
        );
    }
}