package cl.thereyesrecords.disquera.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record RegistroRequest(

    @NotBlank(message = "El nombre es obligatorio")
    @Size(max = 50, message = "El nombre admite hasta 50 caracteres")
    String nombre,

    @NotBlank(message = "El apellido es obligatorio")
    @Size(max = 100, message = "El apellido admite hasta 100 caracteres")
    String apellido,

    @NotBlank(message = "El correo es obligatorio")
    @Email(message = "El correo no es valido")
    @Size(max = 100, message = "El correo admite hasta 100 caracteres")
    @Pattern(
        regexp = "(?i)^[^\\s@]+@(duoc\\.cl|profesor\\.duoc\\.cl|duocuc\\.cl|gmail\\.com)$",
        message = "Debes utilizar un correo Gmail o institucional Duoc"
    )
    String correo,

    @NotBlank(message = "La contrasena es obligatoria")
    @Size(
        min = 8,
        max = 72,
        message = "La contrasena debe tener entre 8 y 72 caracteres"
    )
    String contrasena,

    @Size(max = 20)
    String telefono,

    @Size(max = 300, message = "La direccion admite hasta 300 caracteres")
    @NotBlank(message = "La direccion es obligatoria")
    String direccion,

    @Size(
        min = 7,
        max = 9,
        message = "El RUN debe tener entre 7 y 9 caracteres"
    )
    @NotBlank(message = "El RUN es obligatorio")
    String run,

    @PastOrPresent(
        message = "La fecha de nacimiento no puede ser futura"
    )
    LocalDate fechaNacimiento,

    @NotBlank(message = "La region es obligatoria")
    @Size(max = 100)
    String region,

    @NotBlank(message = "La comuna es obligatoria")
    @Size(max = 100)
    String comuna

) {

    public RegistroRequest(
            String nombre,
            String apellido,
            String correo,
            String contrasena,
            String telefono,
            String direccion,
            String run,
            LocalDate fechaNacimiento) {

        this(
            nombre,
            apellido,
            correo,
            contrasena,
            telefono,
            direccion,
            run,
            fechaNacimiento,
            null,
            null
        );
    }
}