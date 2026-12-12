
package cl.thereyesrecords.disquera.service;

import java.time.LocalDate;
import java.util.Locale;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import cl.thereyesrecords.disquera.model.Usuario;
import cl.thereyesrecords.disquera.repository.UsuarioRepository;
import cl.thereyesrecords.disquera.util.RutValidator;
import cl.thereyesrecords.disquera.util.ZonaRegistroValidator;

@Service
public class UsuarioService {

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;

    public UsuarioService(
            UsuarioRepository usuarioRepository,
            PasswordEncoder passwordEncoder) {

        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;

    }

    // Compatibilidad con llamadas anteriores.

    public Usuario registrarCliente(
            String nombre,
            String apellido,
            String correo,
            String contrasena,
            String telefono,
            String direccion) {

        return registrarCliente(
            nombre,
            apellido,
            correo,
            contrasena,
            telefono,
            direccion,
            null,
            null
        );

    }

    // Registro actualizado de clientes.

    public Usuario registrarCliente(
            String nombre,
            String apellido,
            String correo,
            String contrasena,
            String telefono,
            String direccion,
            String run,
            LocalDate fechaNacimiento) {

        return registrarInterno(
            nombre, apellido, correo, contrasena,
            telefono, direccion, run, fechaNacimiento,
            null, null
        );
    }

    // Registro publico con datos de despacho.

    public Usuario registrarCliente(
            String nombre,
            String apellido,
            String correo,
            String contrasena,
            String telefono,
            String direccion,
            String run,
            LocalDate fechaNacimiento,
            String region,
            String comuna) {

        if (direccion == null || direccion.isBlank()
                || direccion.length() > 300) {

            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "La direccion es obligatoria y admite hasta 300 caracteres"
            );
        }

        if (!ZonaRegistroValidator.esValida(region, comuna)) {

            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "La region y la comuna no son validas"
            );
        }

        return registrarInterno(
            nombre, apellido, correo, contrasena,
            telefono, direccion, run, fechaNacimiento,
            region.trim(), comuna.trim()
        );
    }

    private Usuario registrarInterno(
            String nombre,
            String apellido,
            String correo,
            String contrasena,
            String telefono,
            String direccion,
            String run,
            LocalDate fechaNacimiento,
            String region,
            String comuna) {

        // Validar campos obligatorios.

        if (nombre == null || nombre.isBlank() ||
            apellido == null || apellido.isBlank() ||
            correo == null || correo.isBlank() ||
            contrasena == null || contrasena.isBlank()) {

            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Completa los campos obligatorios"
            );

        }

        // Validar contraseña.

        if (contrasena.length() < 8) {

            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "La contraseña debe tener al menos 8 caracteres"
            );

        }

        // Validar longitud de los datos personales.

        if (nombre.trim().length() > 50) {

            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "El nombre admite hasta 50 caracteres"
            );

        }

        if (apellido.trim().length() > 100) {

            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "El apellido admite hasta 100 caracteres"
            );

        }

        if (correo.trim().length() > 100) {

            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "El correo admite hasta 100 caracteres"
            );

        }

        if (direccion != null && direccion.length() > 300) {

            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "La direccion admite hasta 300 caracteres"
            );

        }

        // BCrypt admite un maximo de 72 bytes.

        if (contrasena.getBytes(
                java.nio.charset.StandardCharsets.UTF_8
            ).length > 72) {

            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "La contrasena supera el limite de 72 bytes"
            );

        }

        // Normalizar el correo.

        String correoLimpio = correo.trim()
                .toLowerCase(Locale.ROOT);

        // Evitar correos duplicados.

        if (usuarioRepository.existsByCorreoIgnoreCase(
                correoLimpio)) {

            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "El correo ya está registrado"
            );

        }

        // Normalizar y validar RUN.

        String runNormalizado = null;

        if (run != null) {

            runNormalizado = RutValidator.normalizar(run);

            if (!RutValidator.esValido(runNormalizado)) {

                throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "El RUN ingresado no es válido"
                );

            }

            // Evitar RUN duplicados.

            if (usuarioRepository.existsByRun(
                    runNormalizado)) {

                throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "El RUN ya está registrado"
                );

            }

        }

        // Impedir fechas de nacimiento futuras.

        if (fechaNacimiento != null &&
            fechaNacimiento.isAfter(LocalDate.now())) {

            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "La fecha de nacimiento no puede ser futura"
            );

        }

        // Crear el nuevo usuario.

        Usuario usuario = new Usuario();

        usuario.setRun(runNormalizado);
        usuario.setNombre(nombre.trim());
        usuario.setApellido(apellido.trim());
        usuario.setCorreo(correoLimpio);

        // Guardar contraseña cifrada mediante BCrypt.

        usuario.setPasswordHash(
            passwordEncoder.encode(contrasena)
        );

        usuario.setFechaNacimiento(fechaNacimiento);
        usuario.setTelefono(telefono);
        usuario.setDireccion(
            direccion == null ? null : direccion.trim()
        );

        usuario.setRegion(region);
        usuario.setComuna(comuna);

        // El registro público siempre crea clientes.

        usuario.setRol("cliente");
        usuario.setActivo(true);

        // Guardar en MySQL.

        try {

            return usuarioRepository.saveAndFlush(usuario);

        } catch (DataIntegrityViolationException ex) {

            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "El registro entra en conflicto con los datos existentes"
            );

        }

    }

}
