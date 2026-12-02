package com.proyecto.servicios.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

import java.math.BigDecimal;
import java.time.Duration;

/**
 * Reglas de negocio de los pagos de servicios ({@code pagos.*}). Se validan al arrancar.
 *
 * @param montoMaximo              importe máximo de un solo pago (monto + comisión)
 * @param limiteDiario             total que una cuenta puede pagar en un día natural
 * @param ventanaDuplicadoRecarga  tiempo en que una recarga idéntica se considera duplicada (el proveedor usa 15 min)
 * @param ventanaDuplicadoServicio tiempo en que un pago de servicio idéntico se considera duplicado (el proveedor usa 24 h)
 * @param esperaConfirmacion       espera mínima entre sendTx y confirmTx que exige el proveedor (62 s)
 * @param vigenciaConfirmacion     tiempo durante el que el proveedor acepta confirmTx (24 h)
 * @param esperaMaximaVerificacion tope del intervalo entre dos confirmTx de un mismo pago
 * @param esperaPendiente          tiempo tras el cual un pago que sigue PENDIENTE (p. ej. por una caída de
 *                                 la aplicación a mitad del envío) pasa a conciliarse
 * @param conciliacion             tarea programada que concilia los pagos sin resultado
 */
@Validated
@ConfigurationProperties(prefix = "pagos")
public record PagosProperties(
        @NotNull @Positive @Digits(integer = 10, fraction = 2) @DefaultValue("10000.00") BigDecimal montoMaximo,
        @NotNull @Positive @Digits(integer = 13, fraction = 2) @DefaultValue("20000.00") BigDecimal limiteDiario,
        @NotNull @DefaultValue("15m") Duration ventanaDuplicadoRecarga,
        @NotNull @DefaultValue("24h") Duration ventanaDuplicadoServicio,
        @NotNull @DefaultValue("62s") Duration esperaConfirmacion,
        @NotNull @DefaultValue("24h") Duration vigenciaConfirmacion,
        @NotNull @DefaultValue("30m") Duration esperaMaximaVerificacion,
        @NotNull @DefaultValue("3m") Duration esperaPendiente,
        @NotNull @Valid @DefaultValue Conciliacion conciliacion) {

    /**
     * @param habilitada activa la tarea programada (las pruebas la apagan y la invocan directamente)
     * @param lote       pagos que se concilian por ejecución
     */
    public record Conciliacion(
            @DefaultValue("true") boolean habilitada,
            @Min(1) @Max(500) @DefaultValue("50") int lote) {
    }
}
