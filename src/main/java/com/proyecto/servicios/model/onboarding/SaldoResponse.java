package com.proyecto.servicios.model.onboarding;

import com.proyecto.servicios.enums.EstatusCuenta;

import java.math.BigDecimal;

/** Proyección de la consulta de saldo: solo lee las columnas necesarias. */
public record SaldoResponse(String numeroCuenta, BigDecimal saldo, EstatusCuenta estatus) {
}
