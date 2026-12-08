package com.proyecto.servicios.model.seguridad;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * @param reenviarEnSegundos espera antes de poder pedir otro código
 * @param expiraEn           segundos de vigencia del código enviado
 */
public record EnvioCodigoResponse(
        @Schema(example = "60") long reenviarEnSegundos,
        @Schema(example = "300") long expiraEn,
        @Schema(example = "ju***@correo.com") String correoEnmascarado) {
}
