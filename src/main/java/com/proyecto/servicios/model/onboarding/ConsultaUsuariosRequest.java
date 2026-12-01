package com.proyecto.servicios.model.onboarding;

import com.proyecto.servicios.model.ConsultaPaginada;
import com.proyecto.servicios.validacion.CorreoElectronico;
import com.proyecto.servicios.validacion.NumeroPagina;
import com.proyecto.servicios.validacion.TamanioPagina;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Positive;

/** Criterios de la consulta única de usuarios de acceso, opcionales y combinables. */
public record ConsultaUsuariosRequest(
        @CorreoElectronico String correo,
        @Schema(description = "true = usuarios activos; false = inactivos")
        Boolean activo,
        @Schema(description = "Usuario de este cliente")
        @Positive(message = "debe ser mayor a cero") Integer clienteId,
        @Schema(description = "Página, desde 0 (por omisión 0)") @NumeroPagina Integer pagina,
        @Schema(description = "Registros por página, de 1 a 100 (por omisión 20)") @TamanioPagina Integer tamanio)
        implements ConsultaPaginada {
}
