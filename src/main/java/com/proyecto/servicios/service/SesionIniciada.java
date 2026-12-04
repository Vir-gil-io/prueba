package com.proyecto.servicios.service;

import com.proyecto.servicios.entity.seguridad.Sesion;

/**
 * Resultado de iniciar una sesión.
 *
 * @param reemplazada sesión ACTIVA que se cerró por este acceso; {@code null} si no había ninguna
 */
public record SesionIniciada(Sesion sesion, Sesion reemplazada) {
}
