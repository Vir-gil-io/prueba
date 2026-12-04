package com.proyecto.servicios.service.exception;

/** El usuario ya recibió el máximo de códigos por correo en la última hora (429). */
public class LimiteEnviosException extends LimiteSolicitudesException {

    public LimiteEnviosException(long segundosEspera) {
        super("LIMITE_ENVIOS", "Pediste demasiados códigos. Intenta de nuevo en " + minutos(segundosEspera),
                segundosEspera);
    }

    private static String minutos(long segundos) {
        long minutos = Math.max(1, (segundos + 59) / 60);
        return minutos == 1 ? "1 minuto" : minutos + " minutos";
    }
}
