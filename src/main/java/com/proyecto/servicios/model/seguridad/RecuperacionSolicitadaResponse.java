package com.proyecto.servicios.model.seguridad;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Igual para cualquier correo, registrado o no.
 *
 * @param reenviarEnSegundos espera antes de poder pedir otro código
 * @param expiraEn           segundos de vigencia del código
 */
public record RecuperacionSolicitadaResponse(
        @Schema(example = "60") long reenviarEnSegundos,
        @Schema(example = "600") long expiraEn) {
}
