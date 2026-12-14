package cl.thereyesrecords.disquera.controller;

import java.time.LocalDate;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.transaction.annotation.Transactional;

import cl.thereyesrecords.disquera.model.Usuario;
import cl.thereyesrecords.disquera.repository.UsuarioRepository;
import cl.thereyesrecords.disquera.util.RutValidator;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.PastOrPresent;

@RestController
@RequestMapping("/api/v1/perfil")
@io.swagger.v3.oas.annotations.security.SecurityRequirement(name = "bearerAuth")
public class PerfilController {

    private final UsuarioRepository usuarioRepository;
    private final EntityManager entityManager;

    public PerfilController(
            UsuarioRepository usuarioRepository,
            EntityManager entityManager) {

        this.usuarioRepository = usuarioRepository;
        this.entityManager = entityManager;
    }

    private Usuario obtenerUsuario(Jwt jwt) {

        if (jwt == null) {
            throw new ResponseStatusException(
                HttpStatus.UNAUTHORIZED,
                "Debes iniciar sesión"
            );
        }

        return usuarioRepository
            .findByCorreoIgnoreCase(jwt.getSubject())
            .filter(u -> Boolean.TRUE.equals(u.getActivo()))
            .orElseThrow(() -> new ResponseStatusException(
                HttpStatus.UNAUTHORIZED,
                "Usuario no disponible"
            ));
    }

    @GetMapping
    @Transactional(readOnly = true)
    public PerfilResponse obtenerPerfil(
            @AuthenticationPrincipal Jwt jwt) {

        return convertir(obtenerUsuario(jwt));
    }

    @PutMapping
    @Transactional
    public PerfilResponse actualizarPerfil(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody PerfilRequest datos) {

        Usuario usuario = obtenerUsuario(jwt);

        // Bloquear el registro durante la actualizacion.

        entityManager.refresh(
            usuario,
            LockModeType.PESSIMISTIC_WRITE
        );

        if (!Boolean.TRUE.equals(usuario.getActivo())) {

            throw new ResponseStatusException(
                HttpStatus.UNAUTHORIZED,
                "Usuario no disponible"
            );
        }

        // Validar RUN cuando se proporciona.

        if (datos.run() != null) {

            String run = RutValidator.normalizar(datos.run());

            if (!RutValidator.esValido(run)) {

                throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "El RUN ingresado no es válido"
                );
            }

            // Impedir modificar un RUN ya registrado.

            if (usuario.getRun() != null &&
                !usuario.getRun().equals(run)) {

                throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "No puedes modificar un RUN registrado"
                );
            }

            // Evitar duplicados con otros usuarios.

            if (usuarioRepository.existsByRunAndIdNot(
                    run, usuario.getId())) {

                throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "El RUN ya está registrado"
                );
            }

            usuario.setRun(run);
        }

        // Guardar fecha de nacimiento cuando se proporciona.

        if (datos.fechaNacimiento() != null) {

            usuario.setFechaNacimiento(
                datos.fechaNacimiento()
            );
        }

        // Conservar las funcionalidades anteriores.

        usuario.setNombre(datos.nombre().trim());
        usuario.setApellido(datos.apellido().trim());
        usuario.setTelefono(datos.telefono().trim());
        usuario.setDireccion(datos.direccion().trim());
        usuario.setRegion(datos.region().trim());
        usuario.setComuna(datos.comuna().trim());

        try {

            return convertir(
                usuarioRepository.saveAndFlush(usuario)
            );

        } catch (DataIntegrityViolationException ex) {

            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "Los datos ingresados entran en conflicto con otro registro"
            );
        }
    }

    private PerfilResponse convertir(Usuario usuario) {

        return new PerfilResponse(
            usuario.getId(),
            usuario.getNombre(),
            usuario.getApellido(),
            usuario.getCorreo(),
            usuario.getTelefono(),
            usuario.getDireccion(),
            usuario.getRegion(),
            usuario.getComuna(),
            usuario.getRol(),
            usuario.getRun(),
            usuario.getFechaNacimiento()
        );
    }

    public record PerfilRequest(

        @NotBlank(message = "El nombre es obligatorio")
        @Size(max = 50)
        String nombre,

        @NotBlank(message = "El apellido es obligatorio")
        @Size(max = 100)
        String apellido,

        @NotBlank(message = "El teléfono es obligatorio")
        @Pattern(
            regexp = "^\\+?[0-9]{8,15}$",
            message = "El teléfono no es válido"
        )
        String telefono,

        @NotBlank(message = "La dirección es obligatoria")
        @Size(max = 300)
        String direccion,

        @NotBlank(message = "La región es obligatoria")
        @Size(max = 100)
        String region,

        @NotBlank(message = "La comuna es obligatoria")
        @Size(max = 100)
        String comuna,

        @Size(min = 7, max = 9)
        String run,

        @PastOrPresent(
            message = "La fecha de nacimiento no puede ser futura"
        )
        LocalDate fechaNacimiento

    ) {}

    public record PerfilResponse(

        Long id,
        String nombre,
        String apellido,
        String correo,
        String telefono,
        String direccion,
        String region,
        String comuna,
        String rol,
        String run,
        LocalDate fechaNacimiento

    ) {}
}