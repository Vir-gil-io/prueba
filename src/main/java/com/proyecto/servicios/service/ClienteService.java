package com.proyecto.servicios.service;

import com.proyecto.servicios.model.PaginaResponse;
import com.proyecto.servicios.model.onboarding.ActualizacionClienteRequest;
import com.proyecto.servicios.model.onboarding.ClienteResponse;
import com.proyecto.servicios.model.onboarding.FiltroClientes;
import com.proyecto.servicios.model.onboarding.RegistroClienteRequest;
import com.proyecto.servicios.model.onboarding.RegistroClienteResponse;

public interface ClienteService {

    /** Registra al cliente y, en la misma transacción, crea su cuenta y su usuario de acceso. */
    RegistroClienteResponse registrar(RegistroClienteRequest request);

    ClienteResponse obtenerPorId(Integer id);

    ClienteResponse obtenerPorCurp(String curp);

    ClienteResponse obtenerPorRfc(String rfc);

    ClienteResponse obtenerPorCorreo(String correo);

    ClienteResponse obtenerPorNumeroCuenta(String numeroCuenta);

    PaginaResponse<ClienteResponse> buscar(FiltroClientes filtro, int pagina, int tamanio);

    /** Actualización parcial; con {@code activo=false} aplica la baja lógica. */
    ClienteResponse actualizar(Integer id, ActualizacionClienteRequest request);
}
