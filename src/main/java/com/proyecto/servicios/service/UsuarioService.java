package com.proyecto.servicios.service;

import com.proyecto.servicios.model.seguridad.CambioContrasenaRequest;
import com.proyecto.servicios.entity.onboarding.Cliente;
import com.proyecto.servicios.model.PaginaResponse;
import com.proyecto.servicios.model.onboarding.AgregarUsuarioRequest;
import com.proyecto.servicios.model.onboarding.ConsultaUsuariosRequest;
import com.proyecto.servicios.model.onboarding.UsuarioResponse;
import com.proyecto.servicios.security.UsuarioAutenticado;

public interface UsuarioService {

    /** Lanza {@code ContrasenaInvalidaException} si la contraseña no cumple la política. */
    void validarContrasena(String password);

    /** Crea el usuario de acceso de un cliente recién registrado (correo = nombre de usuario). */
    UsuarioResponse crearParaCliente(Cliente cliente, String password);

    /** Crea el usuario de un cliente que todavía no tiene uno. */
    UsuarioResponse agregar(AgregarUsuarioRequest request);

    /**
     * Consulta única de usuarios: correo, estado y cliente, combinables. Un cliente solo ve su propio
     * usuario; un ejecutivo ve todos.
     */
    PaginaResponse<UsuarioResponse> consultar(ConsultaUsuariosRequest consulta, UsuarioAutenticado solicitante);

    /**
     * Replica en el usuario el correo y el estado del cliente (baja lógica = usuario inactivo). Una baja
     * también cierra la sesión activa del usuario.
     */
    void sincronizarConCliente(Cliente cliente);

    /** {@code true} si otro cliente distinto de {@code clienteIdExcluido} ya usa el correo. */
    boolean correoEnUso(String correo, Integer clienteIdExcluido);

    /**
     * Cambia la contraseña del usuario autenticado. Una contraseña actual incorrecta cuenta como intento
     * fallido de inicio de sesión; al cambiarla se avisa por correo.
     */
    void cambiarContrasena(UsuarioAutenticado usuario, CambioContrasenaRequest request);
}
