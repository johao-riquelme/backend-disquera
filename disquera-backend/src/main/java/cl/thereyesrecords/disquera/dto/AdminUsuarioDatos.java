package cl.thereyesrecords.disquera.dto;

import java.time.LocalDate;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record AdminUsuarioDatos(

    @Size(min = 7, max = 9)
    String run,

    @NotBlank(message = "El nombre es obligatorio")
    @Size(max = 50)
    String nombre,

    @NotBlank(message = "El apellido es obligatorio")
    @Size(max = 100)
    String apellido,

    @PastOrPresent(message = "La fecha de nacimiento no puede ser futura")
    LocalDate fechaNacimiento,

    @Pattern(
        regexp = "^(?:\\+?[0-9]{8,15})?$",
        message = "El telefono no es valido"
    )
    String telefono,

    @NotBlank(message = "La direccion es obligatoria")
    @Size(max = 300)
    String direccion,

    @NotBlank(message = "La region es obligatoria")
    @Size(max = 100)
    String region,

    @NotBlank(message = "La comuna es obligatoria")
    @Size(max = 100)
    String comuna

) {}