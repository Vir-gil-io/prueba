package com.proyecto.servicios.model.onboarding;

import com.proyecto.servicios.enums.EstadoCivil;
import com.proyecto.servicios.enums.Sexo;
import com.proyecto.servicios.validacion.CodigoPostal;
import com.proyecto.servicios.validacion.CorreoElectronico;
import com.proyecto.servicios.validacion.MayorDeEdad;
import com.proyecto.servicios.validacion.NombreLugar;
import com.proyecto.servicios.validacion.NombrePersona;
import com.proyecto.servicios.validacion.Telefono;
import com.proyecto.servicios.validacion.TextoValido;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Null;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Actualización parcial (PATCH) de un cliente. {@code id} identifica al cliente y no cambia. Solo se
 * modifican las secciones y campos enviados; un campo ausente o {@code null} conserva su valor. En
 * los campos opcionales una cadena vacía borra el valor. CURP, RFC y número de cuenta no se pueden
 * modificar: si se envían se rechaza la petición; los campos que asigna el servidor (fechas, versión)
 * no existen en este DTO y también se rechazan. {@code activo=false} da de baja lógica al cliente y
 * {@code activo=true} lo reactiva.
 */
public record ActualizacionClienteRequest(
        @Schema(description = "Cliente a modificar", example = "1", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull(message = "es obligatorio") @Positive(message = "debe ser mayor a cero") Integer id,

        @Valid DatosPersonales datosPersonales,
        @Valid Contacto contacto,
        @Valid Domicilio domicilio,
        @Valid InformacionLaboral informacionLaboral,

        @Schema(description = "false = baja lógica (inactiva usuario y cuentas); true = reactivación", nullable = true)
        Boolean activo,

        @Schema(hidden = true)
        @Null(message = "no se puede modificar") String numeroCuenta) {

    /** {@code true} si la petición no trae ningún cambio (el {@code id} solo identifica al cliente). */
    public boolean estaVacia() {
        return datosPersonales == null && contacto == null && domicilio == null && informacionLaboral == null
                && activo == null;
    }

    public record DatosPersonales(
            @NombrePersona String nombre,
            @Schema(description = "Cadena vacía para eliminarlo")
            @NombrePersona(permitirVacio = true) String segundoNombre,
            @NombrePersona String apellidoPaterno,
            @NombrePersona String apellidoMaterno,
            @Past(message = "no puede ser una fecha futura") @MayorDeEdad LocalDate fechaNacimiento,
            Sexo sexo,
            @NombreLugar String nacionalidad,
            EstadoCivil estadoCivil,
            @Schema(hidden = true) @Null(message = "no se puede modificar") String curp,
            @Schema(hidden = true) @Null(message = "no se puede modificar") String rfc) {
    }

    public record Contacto(
            @CorreoElectronico @Pattern(regexp = ".*\\S.*", message = "no puede estar vacío") String correo,
            @Telefono String telefonoMovil,
            @Schema(description = "Cadena vacía para eliminarlo")
            @Pattern(regexp = "^$|^\\d{10}$", message = "debe contener exactamente 10 dígitos") String telefonoAlternativo) {
    }

    public record Domicilio(
            @TextoValido(max = 100) @Pattern(regexp = ".*\\S.*", message = "no puede estar vacía") String calle,
            @TextoValido(max = 10) @Pattern(regexp = ".*\\S.*", message = "no puede estar vacío") String numeroExterior,
            @Schema(description = "Cadena vacía para eliminarlo")
            @TextoValido(max = 10) String numeroInterior,
            @TextoValido(max = 80) @Pattern(regexp = ".*\\S.*", message = "no puede estar vacía") String colonia,
            @TextoValido(max = 80) @Pattern(regexp = ".*\\S.*", message = "no puede estar vacío") String municipio,
            @NombreLugar String estado,
            @CodigoPostal String codigoPostal,
            @NombreLugar String pais) {
    }

    public record InformacionLaboral(
            @TextoValido(max = 60) @Pattern(regexp = ".*\\S.*", message = "no puede estar vacía") String ocupacion,
            @TextoValido(max = 100) @Pattern(regexp = ".*\\S.*", message = "no puede estar vacía") String empresa,
            @Positive(message = "debe ser mayor a cero")
            @Digits(integer = 10, fraction = 2, message = "admite hasta 10 enteros y 2 decimales") BigDecimal ingresoMensual) {
    }
}
