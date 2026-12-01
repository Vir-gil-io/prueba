package com.proyecto.servicios.model.personas;

import com.proyecto.servicios.model.ConsultaPaginada;
import com.proyecto.servicios.validacion.NombrePersona;
import com.proyecto.servicios.validacion.NumeroPagina;
import com.proyecto.servicios.validacion.TamanioPagina;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Positive;

/**
 * Criterios de la consulta única de personas, opcionales y combinables. Nombre y apellidos se
 * comparan sin distinguir acentos ni mayúsculas.
 */
public record ConsultaPersonasRequest(
        @Positive(message = "debe ser mayor a cero") Integer id,
        @NombrePersona String nombre,
        @NombrePersona String apellidoPaterno,
        @NombrePersona String apellidoMaterno,
        @Schema(description = "Página, desde 0 (por omisión 0)") @NumeroPagina Integer pagina,
        @Schema(description = "Registros por página, de 1 a 100 (por omisión 20)") @TamanioPagina Integer tamanio)
        implements ConsultaPaginada {
}
