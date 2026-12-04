package com.proyecto.servicios.service.exception;

/** Se pidió otro código antes de la espera mínima entre envíos (429). */
public class EsperaReenvioException extends LimiteSolicitudesException {

    public EsperaReenvioException(long segundosEspera) {
        super("ESPERA_REENVIO", "Espera " + segundosEspera + (segundosEspera == 1 ? " segundo" : " segundos")
                + " para pedir otro código", segundosEspera);
    }
}
