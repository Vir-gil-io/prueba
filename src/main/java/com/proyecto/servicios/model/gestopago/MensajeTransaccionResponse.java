package com.proyecto.servicios.model.gestopago;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlElement;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;

/**
 * Nodo {@code <MENSAJE>} de sendTx/confirmTx: además del código y el texto puede traer la
 * referencia, el PIN de un producto canjeable, sus instrucciones y, en confirmTx, el ID de la venta.
 */
@Data
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true, exclude = "pin")
@XmlAccessorType(XmlAccessType.FIELD)
public class MensajeTransaccionResponse extends MensajeResponse {

    @XmlElement(name = "REFERENCIA")
    private String referencia;

    @XmlElement(name = "PIN")
    private String pin;

    @XmlElement(name = "legend")
    private String legend;

    @XmlElement(name = "ID_TX")
    private String idTransaccion;
}
