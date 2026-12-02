package com.proyecto.servicios.service.pagos;

import com.proyecto.servicios.client.ResultadoTransaccionGestoPago;
import com.proyecto.servicios.enums.EstatusPago;
import com.proyecto.servicios.enums.OperacionGestoPago;
import com.proyecto.servicios.repositorys.pagos.PagoServicioRepository;
import org.springframework.stereotype.Component;

/**
 * Traduce la respuesta de GestoPago a una decisión de negocio. Regla general: solo se reintegra el
 * saldo con evidencia de que la venta NO se aplicó; ante la duda el pago queda en verificación.
 *
 * <table>
 *     <caption>Códigos documentados por el proveedor</caption>
 *     <tr><th>Operación</th><th>Código</th><th>Significado</th><th>Decisión</th></tr>
 *     <tr><td>sendTx</td><td>01</td><td>Operación exitosa</td><td>APLICADO (si trae autorización)</td></tr>
 *     <tr><td>sendTx</td><td>82</td><td>Tiempo de espera del proveedor</td><td>INDETERMINADO: confirmTx</td></tr>
 *     <tr><td>sendTx</td><td>06</td><td>Aplicada anteriormente (duplicado)</td>
 *         <td>RECHAZADO si la autorización es de otro pago nuestro; si no, INDETERMINADO</td></tr>
 *     <tr><td>sendTx</td><td>otro</td><td>Error de negocio (p. ej. 02 saldo del distribuidor)</td><td>RECHAZADO</td></tr>
 *     <tr><td>confirmTx</td><td>06 / 01</td><td>La venta fue aplicada</td><td>APLICADO</td></tr>
 *     <tr><td>confirmTx</td><td>70</td><td>La venta no fue aplicada</td><td>RECHAZADO</td></tr>
 *     <tr><td>confirmTx</td><td>otro</td><td>Sin certeza</td><td>INDETERMINADO: nuevo intento</td></tr>
 * </table>
 */
@Component
public class InterpreteRespuestaGestoPago {

    static final String EXITO = "01";
    static final String APLICADA_ANTERIORMENTE = "06";
    static final String TIEMPO_AGOTADO_PROVEEDOR = "82";
    static final String NO_APLICADA = "70";

    private final PagoServicioRepository pagoRepository;

    public InterpreteRespuestaGestoPago(PagoServicioRepository pagoRepository) {
        this.pagoRepository = pagoRepository;
    }

    public Dictamen dictaminar(OperacionGestoPago operacion, ResultadoTransaccionGestoPago resultado, Long pagoId) {
        return switch (resultado.resultado()) {
            case NO_PROCESADA -> Dictamen.NO_PROCESADO;
            case SIN_CONFIRMAR -> Dictamen.INDETERMINADO;
            case RESPONDIDA -> operacion == OperacionGestoPago.SEND_TX
                    ? dictaminarEnvio(resultado, pagoId)
                    : dictaminarConfirmacion(resultado, pagoId);
        };
    }

    private Dictamen dictaminarEnvio(ResultadoTransaccionGestoPago resultado, Long pagoId) {
        String codigo = resultado.codigo();
        String autorizacion = resultado.respuesta().autorizacion();
        if (codigo == null || codigo.isEmpty() || TIEMPO_AGOTADO_PROVEEDOR.equals(codigo)) {
            return Dictamen.INDETERMINADO;
        }
        if (EXITO.equals(codigo)) {
            return autorizacion != null ? Dictamen.APLICADO : Dictamen.INDETERMINADO;
        }
        if (APLICADA_ANTERIORMENTE.equals(codigo)) {
            // El UPC es nuevo y nunca se reenvía; el "06" se refiere a otra venta. Solo es seguro rechazar
            // si esa autorización ya es de otro pago aplicado; si no, confirmTx dará la respuesta.
            return perteneceAOtroPago(autorizacion, pagoId) ? Dictamen.RECHAZADO : Dictamen.INDETERMINADO;
        }
        return Dictamen.RECHAZADO;
    }

    private Dictamen dictaminarConfirmacion(ResultadoTransaccionGestoPago resultado, Long pagoId) {
        String codigo = resultado.codigo();
        String autorizacion = resultado.respuesta().autorizacion();
        if (NO_APLICADA.equals(codigo)) {
            return Dictamen.RECHAZADO;
        }
        if ((APLICADA_ANTERIORMENTE.equals(codigo) || EXITO.equals(codigo)) && autorizacion != null) {
            // Dos ventas distintas no comparten autorización: si ya es de otro pago, esta no se aplicó.
            return perteneceAOtroPago(autorizacion, pagoId) ? Dictamen.RECHAZADO : Dictamen.APLICADO;
        }
        return Dictamen.INDETERMINADO;
    }

    private boolean perteneceAOtroPago(String autorizacion, Long pagoId) {
        return autorizacion != null
                && pagoRepository.existsByNumeroAutorizacionAndEstatusAndIdNot(autorizacion, EstatusPago.APLICADO, pagoId);
    }

    /** Decisión de negocio sobre un pago a partir de la respuesta del proveedor. */
    public enum Dictamen {
        /** El proveedor aplicó la venta. */
        APLICADO,
        /** El proveedor respondió que no la aplicó (error de negocio o duplicado): se reintegra. */
        RECHAZADO,
        /** La solicitud no llegó a procesarse (conexión o HTTP 4xx): se reintegra. */
        NO_PROCESADO,
        /** No hay certeza: el saldo sigue retenido y se concilia con confirmTx. */
        INDETERMINADO
    }
}
