package com.proyecto.servicios.model.onboarding;

/** Resultado del alta: el cliente, su cuenta creada automáticamente y su usuario de acceso. */
public record RegistroClienteResponse(ClienteResponse cliente, CuentaResponse cuenta, UsuarioResponse usuario) {
}
