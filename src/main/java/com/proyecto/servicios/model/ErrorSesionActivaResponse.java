package com.proyecto.servicios.model;

import com.proyecto.servicios.model.seguridad.SesionResponse;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Error 409 {@code SESION_ACTIVA}: dice dónde está abierta la sesión que se cerraría al continuar. */
@Getter
@Setter
@NoArgsConstructor
public class ErrorSesionActivaResponse extends ErrorResponse {

    private SesionResponse sesionActiva;
}
