package cl.thereyesrecords.disquera.service;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Locale;
import java.util.List;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import cl.thereyesrecords.disquera.dto.AdminUsuarioDatos;
import cl.thereyesrecords.disquera.model.Usuario;
import cl.thereyesrecords.disquera.repository.UsuarioRepository;
import cl.thereyesrecords.disquera.util.RutValidator;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;

@Service
public class AdminUsuarioService {

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final EntityManager entityManager;

    public AdminUsuarioService(
            UsuarioRepository usuarioRepository,
            PasswordEncoder passwordEncoder,
            EntityManager entityManager) {

        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
        this.entityManager = entityManager;
    }

    public record UsuarioRespuesta(
        Long id,
        String run,
        String nombre,
        String apellido,
        String correo,
        LocalDate fechaNacimiento,
        String telefono,
        String direccion,
        String region,
        String comuna,
        String rol,
        Boolean activo
    ) {}

    // Consultar un usuario por su ID.

    @Transactional(readOnly = true)
    public UsuarioRespuesta obtener(Long id) {

        Usuario usuario = usuarioRepository
            .findById(id)
            .orElseThrow(() ->
                new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Usuario no encontrado"
                )
            );

        return convertir(usuario);
    }

    // Crear un usuario desde administracion.

    @Transactional
    public UsuarioRespuesta crear(
            AdminUsuarioDatos datos,
            String correo,
            String contrasena,
            String rol) {

        String correoNormalizado =
            correo.trim().toLowerCase(Locale.ROOT);

        String rolNormalizado =
            rol.trim().toLowerCase(Locale.ROOT);

        if (!List.of("admin", "cliente", "vendedor")
                .contains(rolNormalizado)) {

            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Rol no permitido"
            );
        }

        if (usuarioRepository.existsByCorreoIgnoreCase(
                correoNormalizado)) {

            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "El correo ya esta registrado"
            );
        }

        if (contrasena.length() < 8 ||
            contrasena.getBytes(StandardCharsets.UTF_8).length > 72) {

            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "La contrasena no cumple los requisitos"
            );
        }

        if (datos.run() == null || datos.run().isBlank()) {

            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "El RUN es obligatorio"
            );
        }

        Usuario usuario = new Usuario();

        usuario.setCorreo(correoNormalizado);

        usuario.setPasswordHash(
            passwordEncoder.encode(contrasena)
        );

        usuario.setRol(rolNormalizado);
        usuario.setActivo(true);

        aplicarDatos(usuario, datos);

        return guardar(usuario);
    }

    // Editar los datos personales de un usuario.

    @Transactional
    public UsuarioRespuesta editar(
            Long id,
            AdminUsuarioDatos datos) {

        Usuario usuario = entityManager.find(
            Usuario.class,
            id,
            LockModeType.PESSIMISTIC_WRITE
        );

        if (usuario == null) {

            throw new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Usuario no encontrado"
            );
        }

        aplicarDatos(usuario, datos);

        return guardar(usuario);
    }

    // Validar y aplicar datos personales.

    private void aplicarDatos(
            Usuario usuario,
            AdminUsuarioDatos datos) {

        if (datos.run() != null) {

            String run = RutValidator.normalizar(
                datos.run()
            );

            if (!RutValidator.esValido(run)) {

                throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "El RUN ingresado no es valido"
                );
            }

            boolean duplicado;

            if (usuario.getId() == null) {

                duplicado =
                    usuarioRepository.existsByRun(run);

            } else {

                duplicado =
                    usuarioRepository.existsByRunAndIdNot(
                        run,
                        usuario.getId()
                    );
            }

            if (duplicado) {

                throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "El RUN ya esta registrado"
                );
            }

            usuario.setRun(run);
        }

        if (datos.fechaNacimiento() != null &&
            datos.fechaNacimiento().isAfter(LocalDate.now())) {

            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "La fecha de nacimiento no puede ser futura"
            );
        }

        usuario.setNombre(datos.nombre().trim());
        usuario.setApellido(datos.apellido().trim());

        usuario.setFechaNacimiento(
            datos.fechaNacimiento()
        );

        usuario.setTelefono(
            datos.telefono() == null
                ? ""
                : datos.telefono().trim()
        );

        usuario.setDireccion(datos.direccion().trim());
        usuario.setRegion(datos.region().trim());
        usuario.setComuna(datos.comuna().trim());
    }

    private UsuarioRespuesta guardar(Usuario usuario) {

        try {

            return convertir(
                usuarioRepository.saveAndFlush(usuario)
            );

        } catch (DataIntegrityViolationException ex) {

            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "Los datos entran en conflicto con otro usuario"
            );
        }
    }

    private UsuarioRespuesta convertir(Usuario usuario) {

        return new UsuarioRespuesta(
            usuario.getId(),
            usuario.getRun(),
            usuario.getNombre(),
            usuario.getApellido(),
            usuario.getCorreo(),
            usuario.getFechaNacimiento(),
            usuario.getTelefono(),
            usuario.getDireccion(),
            usuario.getRegion(),
            usuario.getComuna(),
            usuario.getRol(),
            usuario.getActivo()
        );
    }

    @Transactional
    public UsuarioRespuesta cambiarEstado(
            Long id,
            Long administradorId,
            boolean activo) {

        // Impedir que un administrador desactive
        // o modifique el estado de su propia cuenta.

        if (id.equals(administradorId)) {

            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "No puedes cambiar el estado de tu propia cuenta"
            );
        }

        // Bloquear el usuario durante la operacion.

        Usuario usuario = entityManager.find(
            Usuario.class,
            id,
            LockModeType.PESSIMISTIC_WRITE
        );

        if (usuario == null) {

            throw new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Usuario no encontrado"
            );
        }

        entityManager.refresh(
            usuario,
            LockModeType.PESSIMISTIC_WRITE
        );

        // Proteger las cuentas administrativas.

        if ("admin".equalsIgnoreCase(usuario.getRol())) {

            throw new ResponseStatusException(
                HttpStatus.FORBIDDEN,
                "Las cuentas administrativas estan protegidas"
            );
        }

        // Evitar modificaciones innecesarias.

        if (Boolean.TRUE.equals(usuario.getActivo()) == activo) {

            return convertir(usuario);
        }

        // Cambiar estado de la cuenta.

        usuario.setActivo(activo);

        // Invalidar todos los tokens anteriores.

        usuario.incrementarVersionSesion();

        return guardar(usuario);
    }

    // Cambiar el rol de un cliente o vendedor.

    @Transactional
    public UsuarioRespuesta cambiarRol(
            Long id,
            Long administradorId,
            String nuevoRol) {

        if (id.equals(administradorId)) {

            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "No puedes cambiar el rol de tu propia cuenta"
            );
        }

        String rolNormalizado = nuevoRol == null
                ? ""
                : nuevoRol.trim().toLowerCase(Locale.ROOT);

        if (!List.of("cliente", "vendedor")
                .contains(rolNormalizado)) {

            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Solo se permite cambiar entre cliente y vendedor"
            );
        }

        Usuario usuario = entityManager.find(
            Usuario.class,
            id,
            LockModeType.PESSIMISTIC_WRITE
        );

        if (usuario == null) {

            throw new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Usuario no encontrado"
            );
        }

        entityManager.refresh(
            usuario,
            LockModeType.PESSIMISTIC_WRITE
        );

        if ("admin".equalsIgnoreCase(usuario.getRol())) {

            throw new ResponseStatusException(
                HttpStatus.FORBIDDEN,
                "Las cuentas administrativas estan protegidas"
            );
        }

        if (rolNormalizado.equalsIgnoreCase(usuario.getRol())) {

            return convertir(usuario);
        }

        usuario.setRol(rolNormalizado);

        // Invalidar access tokens y refresh tokens anteriores.

        usuario.incrementarVersionSesion();

        return guardar(usuario);
    }
}