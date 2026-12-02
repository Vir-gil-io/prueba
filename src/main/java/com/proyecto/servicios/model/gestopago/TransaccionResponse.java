package com.proyecto.servicios.model.gestopago;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlRootElement;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Respuesta XML de {@code sendTx.do} y {@code confirmTx.do}.
 *
 * <p>No se mapean {@code SALDO}/{@code SALDO_F}: son el saldo del distribuidor ante el proveedor,
 * un dato interno que nunca debe llegar al cliente.</p>
 */
@Data
@NoArgsConstructor
@XmlRootElement(name = "RESPONSE")
@XmlAccessorType(XmlAccessType.FIELD)
public class TransaccionResponse {

    @XmlElement(name = "ID_TX")
    private String idTransaccion;

    @XmlElement(name = "NUM_AUTORIZACION")
    private String numeroAutorizacion;

    @XmlElement(name = "COMISION")
    private String comision;

    @XmlElement(name = "MONTO")
    private String monto;

    @XmlElement(name = "FECHA")
    private String fecha;

    @XmlElement(name = "MENSAJE")
    private MensajeTransaccionResponse mensaje;

    public String codigo() {
        return mensaje == null || mensaje.getCodigo() == null ? null : mensaje.getCodigo().trim();
    }

    public String texto() {
        return mensaje == null ? null : mensaje.getTexto();
    }

    /** sendTx informa el ID en la raíz; confirmTx, dentro de MENSAJE. Los valores no positivos son "sin venta". */
    public Long idTransaccionProveedor() {
        Long raiz = numeroPositivo(idTransaccion);
        return raiz != null ? raiz : numeroPositivo(mensaje == null ? null : mensaje.getIdTransaccion());
    }

    /** El proveedor usa -1 o 0 cuando no hay autorización. */
    public String autorizacion() {
        if (numeroAutorizacion == null) {
            return null;
        }
        String valor = numeroAutorizacion.trim();
        return valor.isEmpty() || "0".equals(valor) || valor.startsWith("-") ? null : valor;
    }

    private static Long numeroPositivo(String valor) {
        if (valor == null) {
            return null;
        }
        try {
            long numero = Long.parseLong(valor.trim());
            return numero > 0 ? numero : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
