package com.proyecto.servicios.model.onboarding;

import com.proyecto.servicios.enums.EstatusCuenta;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

public record CuentaResponse(
        Long id,
        String numeroCuenta,
        Integer clienteId,
        BigDecimal saldo,
        EstatusCuenta estatus,
        OffsetDateTime fechaApertura,
        OffsetDateTime fechaActualizacion) {
}
