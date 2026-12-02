package com.proyecto.servicios.model.pagos;

import com.proyecto.servicios.validacion.ClaveIdempotencia;
import com.proyecto.servicios.validacion.Importe;
import com.proyecto.servicios.validacion.NumeroCuenta;
import com.proyecto.servicios.validacion.ReferenciaPago;
import com.proyecto.servicios.validacion.Telefono;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

/**
 * Solicitud de pago de un servicio o recarga. Solo trae lo que decide el cliente: la comisión, el
 * total, el UPC, la hora y el estatus los calcula el servidor (enviarlos responde 400
 * {@code CAMPO_NO_PERMITIDO}).
 *
 * <p>El teléfono y la referencia son opcionales aquí porque cada producto exige uno u otro; el
 * servicio valida la combinación contra el catálogo.</p>
 */
public record PagoServicioRequest(
        @Schema(description = "Clave única que genera el cliente (p. ej. un UUID). Repetir la petición con la misma "
                + "clave devuelve el mismo pago sin cobrar otra vez", example = "7f1c2e9a-5b0d-4a8e-9f61-2c3d4e5f6a7b")
        @NotBlank(message = "es obligatoria") @ClaveIdempotencia String claveIdempotencia,
        @Schema(description = "Cuenta del cliente autenticado de la que se descuenta el pago", example = "1234567897")
        @NotBlank(message = "es obligatorio") @NumeroCuenta String numeroCuenta,
        @Schema(description = "idServicio del catálogo de productos", example = "76")
        @NotNull(message = "es obligatorio") @Positive(message = "debe ser mayor a cero") Integer idServicio,
        @Schema(description = "idProducto del catálogo de productos", example = "205")
        @NotNull(message = "es obligatorio") @Positive(message = "debe ser mayor a cero") Integer idProducto,
        @Schema(description = "Referencia del recibo; obligatoria en pagos de servicio (tipoFront 2)", example = "25720381")
        @ReferenciaPago String referencia,
        @Schema(description = "Número a recargar; obligatorio en recargas (tipoFront 1)", example = "5555555551")
        @Telefono String telefono,
        @Schema(description = "Importe a pagar. En recargas debe coincidir con el precio del catálogo", example = "601.99")
        @NotNull(message = "es obligatorio") @Importe BigDecimal monto) {
}
