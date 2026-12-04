package com.proyecto.servicios.service.correo;

/** Envía un correo por el proveedor configurado. */
public interface NotificadorCorreo {

    /**
     * Envía el mensaje.
     *
     * @return el id que el proveedor asignó al mensaje
     * @throws com.proyecto.servicios.service.exception.CorreoNoDisponibleException si no se pudo enviar
     */
    String enviar(MensajeCorreo mensaje);
}
