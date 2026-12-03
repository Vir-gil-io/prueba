package com.proyecto.servicios.security;

import com.proyecto.servicios.enums.Rol;

/**
 * Principal de la petición autenticada con JWT.
 *
 * @param clienteId cliente titular; {@code null} para un {@link Rol#EJECUTIVO}
 * @param rol       se lee de la base en cada petición, no del token
 */
public record UsuarioAutenticado(Integer usuarioId, Integer clienteId, String correo, Rol rol) {

    public boolean esEjecutivo() {
        return rol == Rol.EJECUTIVO;
    }

    /**
     * Cliente al que se limitan las consultas: el propio para un cliente; {@code null} (sin límite)
     * para un ejecutivo.
     */
    public Integer clienteVisible() {
        return esEjecutivo() ? null : clienteId;
    }
}
