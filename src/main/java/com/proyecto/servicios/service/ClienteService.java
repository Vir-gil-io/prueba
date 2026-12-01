package com.proyecto.servicios.service;

import com.proyecto.servicios.model.PaginaResponse;
import com.proyecto.servicios.model.onboarding.ActualizacionClienteRequest;
import com.proyecto.servicios.model.onboarding.ClienteResponse;
import com.proyecto.servicios.model.onboarding.ConsultaClientesRequest;
import com.proyecto.servicios.model.onboarding.RegistroClienteRequest;
import com.proyecto.servicios.model.onboarding.RegistroClienteResponse;

public interface ClienteService {

    /** Registra al cliente y, en la misma transacción, crea su cuenta y su usuario de acceso. */
    RegistroClienteResponse registrar(RegistroClienteRequest request);

    /**
     * Consulta única de clientes: id, CURP, RFC, correo, número de cuenta, nombre, apellidos, estado y
     * rango de fechas de registro, combinables. Sin criterios devuelve todos, paginados.
     */
    PaginaResponse<ClienteResponse> consultar(ConsultaClientesRequest consulta);

    /** Actualización parcial del cliente {@code request.id()}; con {@code activo=false} aplica la baja lógica. */
    ClienteResponse actualizar(ActualizacionClienteRequest request);
}
