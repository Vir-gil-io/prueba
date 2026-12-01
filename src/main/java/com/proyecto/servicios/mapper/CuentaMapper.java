package com.proyecto.servicios.mapper;

import com.proyecto.servicios.entity.onboarding.Cuenta;
import com.proyecto.servicios.model.onboarding.CuentaResponse;
import org.springframework.stereotype.Component;

@Component
public class CuentaMapper {

    /** {@code getCliente().getId()} no inicializa el proxy LAZY del cliente: Hibernate ya conoce el id. */
    public CuentaResponse toResponse(Cuenta cuenta) {
        return new CuentaResponse(
                cuenta.getId(),
                cuenta.getNumeroCuenta(),
                cuenta.getCliente().getId(),
                cuenta.getSaldo(),
                cuenta.getEstatus(),
                cuenta.getFechaApertura(),
                cuenta.getFechaActualizacion());
    }
}
