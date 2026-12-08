package com.proyecto.servicios.model.catalogos;

import com.proyecto.servicios.validacion.CodigoPostal;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

public record ConsultaCodigoPostalRequest(
        @Schema(example = "03100") @NotBlank(message = "es obligatorio") @CodigoPostal String codigoPostal) {
}
