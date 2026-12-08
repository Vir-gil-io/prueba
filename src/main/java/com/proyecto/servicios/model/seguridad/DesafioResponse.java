package com.proyecto.servicios.model.seguridad;

import com.proyecto.servicios.enums.MetodoSegundoFactor;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

/**
 * Primer paso del inicio de sesión aprobado: falta el segundo factor.
 *
 * @param desafio identificador del inicio de sesión en curso; se envía en los pasos siguientes
 * @param metodos formas de verificar disponibles para el usuario
 * @param expiraEn segundos para completar el segundo paso
 */
public record DesafioResponse(
        @Schema(example = "6f1c2f8e-3a4b-4c5d-8e9f-0a1b2c3d4e5f") String desafio,
        List<MetodoSegundoFactor> metodos,
        @Schema(example = "300") long expiraEn,
        @Schema(example = "ju***@correo.com") String correoEnmascarado) {
}
