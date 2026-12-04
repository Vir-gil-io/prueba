package com.proyecto.servicios.service;

import com.proyecto.servicios.security.UsuarioAutenticado;
import com.proyecto.servicios.model.PaginaResponse;
import com.proyecto.servicios.model.onboarding.ActualizacionClienteRequest;
import com.proyecto.servicios.model.onboarding.ClienteResponse;
import com.proyecto.servicios.model.onboarding.ConsultaClientesRequest;
import com.proyecto.servicios.model.onboarding.RegistroClienteRequest;
import com.proyecto.servicios.model.onboarding.RegistroClienteResponse;

public interface ClienteService {

    /** Registra al cliente y, en la misma transacción, crea su cuenta y su usuario de acceso. */
    RegistroClienteResponse registrar(RegistroClienteRequest request);

    /** Consulta única de clientes. Un cliente solo se ve a sí mismo; un ejecutivo ve a todos. */
    PaginaResponse<ClienteResponse> consultar(ConsultaClientesRequest consulta, UsuarioAutenticado solicitante);

    /**
     * Actualización parcial. Un cliente solo modifica sus propios datos y no puede darse de baja ni
     * reactivarse; un ejecutivo modifica a cualquier cliente.
     */
    ClienteResponse actualizar(ActualizacionClienteRequest request, UsuarioAutenticado solicitante);
}
