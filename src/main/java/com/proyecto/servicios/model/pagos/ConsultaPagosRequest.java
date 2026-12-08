package com.proyecto.servicios.model.pagos;

import com.proyecto.servicios.enums.EstatusPago;
import com.proyecto.servicios.model.ConsultaPaginada;
import com.proyecto.servicios.validacion.ClaveIdempotencia;
import com.proyecto.servicios.validacion.NumeroCuenta;
import com.proyecto.servicios.validacion.NumeroPagina;
import com.proyecto.servicios.validacion.TamanioPagina;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Positive;

import java.time.LocalDate;

/**
 * Criterios de la consulta única de pagos, opcionales y combinables. El resultado siempre se
 * limita a los pagos del cliente autenticado.
 */
public record ConsultaPagosRequest(
        @Schema(description = "Folio del pago") @Positive(message = "debe ser mayor a cero") Long id,
        @NumeroCuenta String numeroCuenta,
        @Schema(description = "Por ejemplo EN_VERIFICACION para ver los pagos que siguen en conciliación")
        EstatusPago estatus,
        @Schema(description = "Pagos creados desde esta fecha (inclusive)", example = "2026-01-01") LocalDate fechaDesde,
        @Schema(description = "Pagos creados hasta esta fecha (inclusive)", example = "2026-12-31") LocalDate fechaHasta,
        @Schema(description = "Clave de idempotencia con la que se envió el pago; sirve para saber si un pago "
                + "cuya respuesta no llegó ya existe antes de reintentarlo")
        @ClaveIdempotencia String claveIdempotencia,
        @Schema(description = "Página, desde 0 (por omisión 0)") @NumeroPagina Integer pagina,
        @Schema(description = "Registros por página, de 1 a 100 (por omisión 20)") @TamanioPagina Integer tamanio)
        implements ConsultaPaginada {
}
