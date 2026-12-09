package com.proyecto.servicios.model.seguridad;

import io.swagger.v3.oas.annotations.media.Schema;

/** Llave de un dispositivo recordado. Solo viaja una vez, en la respuesta que la emite. */
public record DispositivoRecordadoResponse(
        @Schema(description = "Llave que el dispositivo guarda y envía como código con el método DISPOSITIVO")
        String llave,
        @Schema(description = "Segundos que faltan para que venza (a la medianoche, hora del centro de México)",
                example = "50400")
        long venceEn) {

    @Override
    public String toString() {
        return "DispositivoRecordadoResponse[llave=***, venceEn=" + venceEn + "]";
    }
}
