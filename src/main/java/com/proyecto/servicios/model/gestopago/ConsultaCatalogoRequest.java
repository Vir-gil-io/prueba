package com.proyecto.servicios.model.gestopago;

import com.proyecto.servicios.enums.GrupoCatalogo;
import com.proyecto.servicios.model.ConsultaPaginada;
import com.proyecto.servicios.validacion.NumeroPagina;
import com.proyecto.servicios.validacion.TamanioPagina;
import com.proyecto.servicios.validacion.TextoValido;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;

/**
 * Consulta del catálogo con criterios opcionales y combinables. Todos vacíos devuelven el catálogo
 * completo, del grupo más usado al menos usado y por nombre.
 */
public record ConsultaCatalogoRequest(
        @Schema(description = "Busca en el nombre del servicio y en el de sus productos, sin importar acentos "
                + "ni mayúsculas", example = "telcel")
        @TextoValido(max = 60) String texto,
        GrupoCatalogo grupo,
        @Schema(description = "true: solo servicios que se pueden pagar desde la plataforma")
        Boolean soloDisponibles,
        @NumeroPagina Integer pagina,
        @Max(value = 50, message = "no puede ser mayor a 50") @TamanioPagina Integer tamanio)
        implements ConsultaPaginada {
}
