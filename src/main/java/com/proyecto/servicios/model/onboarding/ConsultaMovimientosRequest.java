package com.proyecto.servicios.model.onboarding;

import com.proyecto.servicios.enums.TipoMovimiento;
import com.proyecto.servicios.model.ConsultaPaginada;
import com.proyecto.servicios.validacion.NumeroCuenta;
import com.proyecto.servicios.validacion.NumeroPagina;
import com.proyecto.servicios.validacion.TamanioPagina;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDate;

/**
 * Criterios de la consulta de movimientos, opcionales y combinables. Un cliente solo ve los
 * movimientos de sus cuentas; un ejecutivo ve todos. Del más reciente al más antiguo.
 */
public record ConsultaMovimientosRequest(
        @NumeroCuenta String numeroCuenta,
        @Schema(description = "CARGO, REINTEGRO o ABONO") TipoMovimiento tipo,
        @Schema(description = "Desde este día, inclusive (hora de la Ciudad de México)") LocalDate fechaDesde,
        @Schema(description = "Hasta este día, inclusive") LocalDate fechaHasta,
        @Schema(description = "Página, desde 0 (por omisión 0)") @NumeroPagina Integer pagina,
        @Schema(description = "Registros por página, de 1 a 100 (por omisión 20)") @TamanioPagina Integer tamanio)
        implements ConsultaPaginada {
}
