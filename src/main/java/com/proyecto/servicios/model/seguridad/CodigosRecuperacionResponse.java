package com.proyecto.servicios.model.seguridad;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

/** Códigos de recuperación de un solo uso. Se muestran una sola vez: el servidor solo guarda su HMAC. */
public record CodigosRecuperacionResponse(
        @Schema(example = "[\"ABCDE-FGHJK\", \"MNPQR-STUVW\"]") List<String> codigos) {

    @Override
    public String toString() {
        return "CodigosRecuperacionResponse[" + (codigos == null ? 0 : codigos.size()) + " códigos]";
    }
}
