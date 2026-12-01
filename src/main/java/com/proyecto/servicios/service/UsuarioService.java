package com.proyecto.servicios.service;

import com.proyecto.servicios.entity.onboarding.Cliente;
import com.proyecto.servicios.model.PaginaResponse;
import com.proyecto.servicios.model.onboarding.AgregarUsuarioRequest;
import com.proyecto.servicios.model.onboarding.UsuarioResponse;
import com.proyecto.servicios.security.UsuarioAutenticado;

public interface UsuarioService {

    /** Lanza {@code ContrasenaInvalidaException} si la contraseña no cumple la política. */
    void validarContrasena(String password);

    /** Crea el usuario de acceso de un cliente recién registrado (correo = nombre de usuario). */
    UsuarioResponse crearParaCliente(Cliente cliente, String password);

    /** PUT /usuarios/agregar: crea el usuario de un cliente que todavía no tiene uno. */
    UsuarioResponse agregar(AgregarUsuarioRequest request);

    /** GET /usuarios/filtro: filtros opcionales combinables. */
    PaginaResponse<UsuarioResponse> filtrar(String correo, Boolean activo, Integer clienteId, int pagina, int tamanio);

    /** Replica en el usuario el correo y el estado del cliente (baja lógica = usuario inactivo). */
    void sincronizarConCliente(Cliente cliente);

    /** {@code true} si otro cliente distinto de {@code clienteIdExcluido} ya usa el correo. */
    boolean correoEnUso(String correo, Integer clienteIdExcluido);

    /** Usuario del token: debe existir y estar activo. */
    UsuarioAutenticado obtenerUsuarioActivo(Integer usuarioId);
}
