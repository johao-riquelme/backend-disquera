
package cl.thereyesrecords.disquera.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record RegistroRequest(

    @NotBlank(message = "El nombre es obligatorio")
    @Size(max = 100)
    String nombre,

    @NotBlank(message = "El apellido es obligatorio")
    @Size(max = 100)
    String apellido,

    @NotBlank(message = "El correo es obligatorio")
    @Email(message = "El correo no es válido")
    @Size(max = 255)
    String correo,

    @NotBlank(message = "La contraseña es obligatoria")
    @Size(min = 8, message = "Mínimo 8 caracteres")
    String contrasena,

    @Size(max = 20)
    String telefono,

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
    LocalDate fechaNacimiento

) {
}
