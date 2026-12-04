package com.proyecto.servicios.model.gestopago;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/** Servicio del catálogo del que se pide el detalle. */
public record DetalleServicioRequest(
        @Schema(example = "133") @NotNull @Positive Integer idServicio) {
}
