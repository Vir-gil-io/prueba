package com.proyecto.servicios.service;

import com.proyecto.servicios.model.onboarding.LoginRequest;
import com.proyecto.servicios.model.onboarding.LoginResponse;
import com.proyecto.servicios.model.seguridad.DesafioRequest;
import com.proyecto.servicios.model.seguridad.DesafioResponse;
import com.proyecto.servicios.model.seguridad.EnvioCodigoResponse;
import com.proyecto.servicios.model.seguridad.SegundoFactorRequest;

/**
 * Inicio de sesión en dos pasos. La contraseña correcta solo abre un desafío; el token se emite cuando
 * el servidor comprueba el segundo factor. Si el usuario ya tiene una sesión activa, debe confirmar
 * que la cierra antes de abrir la nueva.
 */
public interface AuthService {

    /** Valida correo y contraseña y abre el desafío del segundo factor; rechaza credenciales incorrectas y usuarios inactivos. */
    DesafioResponse login(LoginRequest request);

    /** Envía un código nuevo al correo del usuario; el anterior deja de servir. */
    EnvioCodigoResponse enviarCodigoCorreo(DesafioRequest request);

    /**
     * Comprueba el segundo factor y abre la sesión.
     *
     * @throws com.proyecto.servicios.service.exception.SesionActivaException si ya hay una sesión activa;
     *         el desafío queda verificado para confirmar el reemplazo
     */
    LoginResponse verificarSegundoFactor(SegundoFactorRequest request);

    /** Cierra la sesión activa y abre la nueva con un desafío verificado hace menos de 2 minutos. */
    LoginResponse reemplazarSesion(DesafioRequest request);
}
