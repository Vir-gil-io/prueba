package com.proyecto.servicios.service;

import com.proyecto.servicios.entity.onboarding.Cliente;
import com.proyecto.servicios.enums.EstatusCuenta;
import com.proyecto.servicios.model.PaginaResponse;
import com.proyecto.servicios.model.onboarding.ActualizacionCuentaRequest;
import com.proyecto.servicios.model.onboarding.CrearCuentaRequest;
import com.proyecto.servicios.model.onboarding.CuentaResponse;
import com.proyecto.servicios.model.onboarding.SaldoResponse;

import java.math.BigDecimal;

public interface CuentaService {

    /** Abre una cuenta ACTIVA con número único para un cliente activo. */
    CuentaResponse abrirCuenta(Cliente cliente, BigDecimal saldoInicial);

    /** POST /cuentas: crea una cuenta adicional asociada a un cliente. */
    CuentaResponse crear(CrearCuentaRequest request);

    CuentaResponse obtenerPorNumero(String numeroCuenta);

    SaldoResponse consultarSaldo(String numeroCuenta);

    /** Cuentas filtradas por cliente y/o estatus (p. ej. cuentas activas). */
    PaginaResponse<CuentaResponse> buscar(Integer clienteId, EstatusCuenta estatus, int pagina, int tamanio);

    CuentaResponse actualizar(String numeroCuenta, ActualizacionCuentaRequest request);

    /** Al dar de baja a un cliente, sus cuentas activas pasan a INACTIVA. */
    void inactivarCuentasDeCliente(Integer clienteId);
}
