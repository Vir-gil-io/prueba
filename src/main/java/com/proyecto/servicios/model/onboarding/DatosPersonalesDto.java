package com.proyecto.servicios.model.onboarding;

import com.proyecto.servicios.enums.EstadoCivil;
import com.proyecto.servicios.enums.Sexo;
import com.proyecto.servicios.validacion.Curp;
import com.proyecto.servicios.validacion.DatosCoherentes;
import com.proyecto.servicios.validacion.MayorDeEdad;
import com.proyecto.servicios.validacion.NombreLugar;
import com.proyecto.servicios.validacion.NombrePersona;
import com.proyecto.servicios.validacion.Rfc;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;

import java.time.LocalDate;

/**
 * Datos personales del cliente: se usa en el registro y en las respuestas. La CURP debe coincidir con la
 * fecha de nacimiento y el sexo, y el RFC con la fecha ({@link DatosCoherentes}).
 */
@DatosCoherentes
public record DatosPersonalesDto(
        @Schema(example = "Juan")
        @NotBlank(message = "es obligatorio") @NombrePersona String nombre,

        @Schema(example = "Carlos", nullable = true)
        @NombrePersona String segundoNombre,

        @Schema(example = "Pérez")
        @NotBlank(message = "es obligatorio") @NombrePersona String apellidoPaterno,

        @Schema(example = "López")
        @NotBlank(message = "es obligatorio") @NombrePersona String apellidoMaterno,

        @Schema(example = "1990-05-15")
        @NotNull(message = "es obligatoria")
        @Past(message = "no puede ser una fecha futura")
        @MayorDeEdad LocalDate fechaNacimiento,

        @Schema(example = "PELJ900515HDFRPN07")
        @NotBlank(message = "es obligatoria") @Curp String curp,

        @Schema(example = "PELJ900515AB1")
        @NotBlank(message = "es obligatorio") @Rfc String rfc,

        @Schema(example = "H", description = "H (hombre), M (mujer) o X (no binario), como en la CURP")
        @NotNull(message = "es obligatorio") Sexo sexo,

        @Schema(example = "Mexicana")
        @NotBlank(message = "es obligatoria") @NombreLugar String nacionalidad,

        @Schema(example = "SOLTERO")
        @NotNull(message = "es obligatorio") EstadoCivil estadoCivil) {
}
