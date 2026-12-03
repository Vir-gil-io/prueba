package com.proyecto.servicios.service;

import com.proyecto.servicios.security.UsuarioAutenticado;
import com.proyecto.servicios.entity.onboarding.Cliente;
import com.proyecto.servicios.model.PaginaResponse;
import com.proyecto.servicios.model.onboarding.ActualizacionCuentaRequest;
import com.proyecto.servicios.model.onboarding.ConsultaCuentasRequest;
import com.proyecto.servicios.model.onboarding.CrearCuentaRequest;
import com.proyecto.servicios.model.onboarding.CuentaResponse;

import java.math.BigDecimal;

public interface CuentaService {

    /** Abre una cuenta ACTIVA con número único para un cliente activo (uso interno del registro). */
    CuentaResponse abrirCuenta(Cliente cliente, BigDecimal saldoInicial);

    /** Crea una cuenta adicional asociada a un cliente (solo un ejecutivo, ver {@code SeguridadConfig}). */
    CuentaResponse crear(CrearCuentaRequest request);

    /**
     * Consulta única de cuentas: número de cuenta, cliente y estatus, combinables. Incluye el saldo.
     * Un cliente solo ve sus propias cuentas; un ejecutivo ve todas.
     */
    PaginaResponse<CuentaResponse> consultar(ConsultaCuentasRequest consulta, UsuarioAutenticado solicitante);

    /** Cambia el estatus de la cuenta {@code request.numeroCuenta()} respetando las reglas de negocio. */
    CuentaResponse actualizar(ActualizacionCuentaRequest request);

    /** Al dar de baja a un cliente, sus cuentas activas pasan a INACTIVA. */
    void inactivarCuentasDeCliente(Integer clienteId);
}
