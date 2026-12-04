package com.proyecto.servicios.service.correo;

import com.proyecto.servicios.tools.NormalizadorTexto;

/**
 * Correo listo para enviar. {@link #toString()} solo muestra el destinatario enmascarado: el asunto
 * del código de verificación lleva el código y el contenido puede llevar datos del cliente.
 */
public record MensajeCorreo(String destinatario, String asunto, String html, String texto) {

    @Override
    public String toString() {
        return "MensajeCorreo[destinatario=" + NormalizadorTexto.enmascararCorreo(destinatario) + "]";
    }
}
