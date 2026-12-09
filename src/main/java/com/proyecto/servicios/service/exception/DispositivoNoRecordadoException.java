package com.proyecto.servicios.service.exception;

/**
 * La llave del dispositivo no sirve: venció, se anuló o es de otro usuario o plataforma. No cuenta como
 * intento fallido; el cliente sigue con un código como siempre.
 */
public class DispositivoNoRecordadoException extends ReglaNegocioException {

    public DispositivoNoRecordadoException() {
        super("DISPOSITIVO_NO_RECORDADO", "Este dispositivo ya no está recordado. Confirma tu identidad con un código.");
    }
}
