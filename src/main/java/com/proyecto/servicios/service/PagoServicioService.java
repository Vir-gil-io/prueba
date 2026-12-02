package com.proyecto.servicios.service;

import com.proyecto.servicios.model.PaginaResponse;
import com.proyecto.servicios.model.pagos.ConsultaPagosRequest;
import com.proyecto.servicios.model.pagos.PagoServicioRequest;
import com.proyecto.servicios.model.pagos.PagoServicioResponse;
import com.proyecto.servicios.model.pagos.VerificacionPagoRequest;
import com.proyecto.servicios.security.UsuarioAutenticado;

/** Pagos de servicios y recargas con GestoPago, siempre a nombre del cliente autenticado. */
public interface PagoServicioService {

    /**
     * Ejecuta un pago. Si termina RECHAZADO lanza la excepción correspondiente (el saldo ya se
     * reintegró); si el resultado se desconoce devuelve el pago EN_VERIFICACION.
     */
    ResultadoPago pagar(PagoServicioRequest solicitud, UsuarioAutenticado usuario);

    PaginaResponse<PagoServicioResponse> consultar(ConsultaPagosRequest consulta, UsuarioAutenticado usuario);

    /** Concilia ya con el proveedor un pago sin resultado, si el plazo del proveedor lo permite. */
    ResultadoPago verificar(VerificacionPagoRequest solicitud, UsuarioAutenticado usuario);

    /**
     * @param pago     pago resultante
     * @param mensaje  explicación para el cliente
     * @param repetido {@code true} si la clave de idempotencia ya existía y no se hizo un nuevo cargo
     */
    record ResultadoPago(PagoServicioResponse pago, String mensaje, boolean repetido) {
    }
}
