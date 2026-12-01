package com.proyecto.servicios.service;

import com.proyecto.servicios.model.onboarding.LoginRequest;
import com.proyecto.servicios.model.onboarding.LoginResponse;

public interface AuthService {

    /** Valida correo y contraseña y emite un JWT; rechaza credenciales incorrectas y usuarios inactivos. */
    LoginResponse login(LoginRequest request);
}
