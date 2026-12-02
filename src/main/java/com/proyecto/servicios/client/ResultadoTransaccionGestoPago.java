package com.proyecto.servicios.client;

import com.proyecto.servicios.enums.ResultadoInvocacion;
import com.proyecto.servicios.model.gestopago.TransaccionResponse;

/**
 * Lo que ocurrió al invocar sendTx o confirmTx, ya clasificado para que el servicio decida sin
 * conocer Feign ni HTTP.
 *
 * @param resultado          qué se sabe con certeza (ver {@link ResultadoInvocacion})
 * @param respuesta          respuesta interpretada; solo con {@link ResultadoInvocacion#RESPONDIDA}
 * @param solicitudBitacora  JSON enviado antes de cifrarlo (no contiene credenciales)
 * @param respuestaBitacora  XML recibido con el PIN enmascarado, si hubo cuerpo
 * @param httpStatus         código HTTP cuando el proveedor respondió con error
 * @param detalleError       tipo de falla técnica, sin datos sensibles
 * @param duracionMs         duración de la invocación
 */
public record ResultadoTransaccionGestoPago(
        ResultadoInvocacion resultado,
        TransaccionResponse respuesta,
        String solicitudBitacora,
        String respuestaBitacora,
        Integer httpStatus,
        String detalleError,
        long duracionMs) {

    public String codigo() {
        return respuesta == null ? null : respuesta.codigo();
    }
}
