package com.proyecto.servicios.model.gestopago;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlElement;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Nodo {@code <MENSAJE>} de la respuesta XML de GestoPago. */
@Data
@NoArgsConstructor
@XmlAccessorType(XmlAccessType.FIELD)
public class MensajeResponse {

    @XmlElement(name = "CODIGO")
    private String codigo;

    @XmlElement(name = "TEXTO")
    private String texto;
}
