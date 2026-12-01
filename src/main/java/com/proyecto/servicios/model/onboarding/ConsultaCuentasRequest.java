package com.proyecto.servicios.model.onboarding;

import com.proyecto.servicios.enums.EstatusCuenta;
import com.proyecto.servicios.model.ConsultaPaginada;
import com.proyecto.servicios.validacion.NumeroCuenta;
import com.proyecto.servicios.validacion.NumeroPagina;
import com.proyecto.servicios.validacion.TamanioPagina;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Positive;

/**
 * Criterios de la consulta única de cuentas, opcionales y combinables. Cada cuenta del resultado
 * incluye su saldo, así que consultar por {@code numeroCuenta} también es la consulta de saldo.
 */
public record ConsultaCuentasRequest(
        @NumeroCuenta String numeroCuenta,
        @Schema(description = "Cuentas de este cliente")
        @Positive(message = "debe ser mayor a cero") Integer clienteId,
        @Schema(description = "Por ejemplo ACTIVA para consultar las cuentas activas")
        EstatusCuenta estatus,
        @Schema(description = "Página, desde 0 (por omisión 0)") @NumeroPagina Integer pagina,
        @Schema(description = "Registros por página, de 1 a 100 (por omisión 20)") @TamanioPagina Integer tamanio)
        implements ConsultaPaginada {
}
