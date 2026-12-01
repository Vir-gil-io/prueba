package com.proyecto.servicios.security;

/** Principal de la petición autenticada con JWT. */
public record UsuarioAutenticado(Integer usuarioId, Integer clienteId, String correo) {
}
