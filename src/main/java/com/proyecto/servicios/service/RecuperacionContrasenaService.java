package com.proyecto.servicios.service;

import com.proyecto.servicios.model.seguridad.RecuperacionSolicitadaResponse;
import com.proyecto.servicios.model.seguridad.RestablecimientoContrasenaRequest;
import com.proyecto.servicios.model.seguridad.SolicitudRecuperacionRequest;

/** "Olvidé mi contraseña": código por correo y contraseña nueva, sin sesión iniciada. */
public interface RecuperacionContrasenaService {

    /** Envía el código si el correo es de un usuario activo; la respuesta no revela si existe. */
    RecuperacionSolicitadaResponse solicitar(SolicitudRecuperacionRequest request);

    /** Con el código vigente fija la contraseña nueva, cierra la sesión abierta y lo avisa por correo. */
    void restablecer(RestablecimientoContrasenaRequest request);
}
