package com.proyecto.servicios.model.onboarding;

import com.proyecto.servicios.model.ConsultaPaginada;
import com.proyecto.servicios.validacion.CorreoElectronico;
import com.proyecto.servicios.validacion.Curp;
import com.proyecto.servicios.validacion.NombrePersona;
import com.proyecto.servicios.validacion.NumeroCuenta;
import com.proyecto.servicios.validacion.NumeroPagina;
import com.proyecto.servicios.validacion.Rfc;
import com.proyecto.servicios.validacion.TamanioPagina;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Positive;

import java.time.LocalDate;

/**
 * Criterios de la consulta única de clientes. Todos son opcionales y se combinan (deben cumplirse
 * todos los que se envíen); sin criterios devuelve todos los clientes, paginados. Nombre y apellidos
 * se comparan sin distinguir acentos ni mayúsculas.
 */
public record ConsultaClientesRequest(
        @Schema(description = "Identificador del cliente")
        @Positive(message = "debe ser mayor a cero") Integer id,
        @Curp(verificarDigito = false) String curp,
        @Rfc String rfc,
        @CorreoElectronico String correo,
        @Schema(description = "Número de una de las cuentas del cliente")
        @NumeroCuenta String numeroCuenta,
        @NombrePersona String nombre,
        @NombrePersona String apellidoPaterno,
        @NombrePersona String apellidoMaterno,
        @Schema(description = "true = clientes activos; false = dados de baja")
        Boolean activo,
        @Schema(description = "Registrados desde este día (inclusive), formato AAAA-MM-DD")
        LocalDate fechaDesde,
        @Schema(description = "Registrados hasta este día (inclusive), formato AAAA-MM-DD")
        LocalDate fechaHasta,
        @Schema(description = "Página, desde 0 (por omisión 0)") @NumeroPagina Integer pagina,
        @Schema(description = "Registros por página, de 1 a 100 (por omisión 20)") @TamanioPagina Integer tamanio)
        implements ConsultaPaginada {
}
