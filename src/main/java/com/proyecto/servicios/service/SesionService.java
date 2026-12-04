package com.proyecto.servicios.service;

import com.proyecto.servicios.entity.onboarding.Usuario;
import com.proyecto.servicios.entity.seguridad.Sesion;
import com.proyecto.servicios.enums.Plataforma;
import com.proyecto.servicios.model.onboarding.LoginResponse;
import com.proyecto.servicios.model.seguridad.SesionResponse;
import com.proyecto.servicios.security.UsuarioAutenticado;

import java.util.Optional;

/** Sesión única por usuario, controlada por el servidor. */
public interface SesionService {

    /**
     * Abre una sesión ACTIVA. Si el usuario ya tenía una, la marca REEMPLAZADA. Bloquea la fila del
     * usuario para que dos inicios simultáneos terminen con una sola sesión activa.
     */
    SesionIniciada iniciar(Usuario usuario, Plataforma plataforma, String dispositivo);

    /** Sesión ACTIVA y vigente del usuario; una que ya venció se marca EXPIRADA y no cuenta. */
    Optional<SesionResponse> activaDe(Integer usuarioId);

    /**
     * Valida que la sesión del token autorice el acceso y devuelve el principal de la petición.
     *
     * @param registrarActividad {@code false} para el latido, que no debe mantener viva la sesión
     * @throws com.proyecto.servicios.security.SesionInvalidaException si la sesión no autoriza el acceso
     * @throws com.proyecto.servicios.service.exception.UsuarioInactivoException si el usuario está inactivo
     */
    UsuarioAutenticado validarAcceso(Integer usuarioId, String sid, boolean registrarActividad);

    /** JWT de la sesión, con vigencia limitada a la duración máxima de la sesión. */
    LoginResponse emitirToken(Sesion sesion);

    LoginResponse renovar(UsuarioAutenticado usuario);

    SesionResponse consultar(UsuarioAutenticado usuario);

    void cerrar(UsuarioAutenticado usuario);

    /** Cierra la sesión activa del usuario, si tiene una (baja del cliente, reinicio del 2FA). */
    void cerrarTodas(Integer usuarioId, String motivo);
}
