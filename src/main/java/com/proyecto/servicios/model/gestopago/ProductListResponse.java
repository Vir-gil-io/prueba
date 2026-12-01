package com.proyecto.servicios.model.gestopago;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlElementWrapper;
import jakarta.xml.bind.annotation.XmlRootElement;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/** Modelo raíz de la respuesta XML de {@code getProductList.do}. */
@Data
@NoArgsConstructor
@XmlRootElement(name = "RESPONSE")
@XmlAccessorType(XmlAccessType.FIELD)
public class ProductListResponse {

    @XmlElement(name = "MENSAJE")
    private MensajeResponse mensaje;

    @XmlElementWrapper(name = "PRODUCTOS")
    @XmlElement(name = "producto")
    private List<ProductoResponse> productos = new ArrayList<>();

    /** GestoPago reporta éxito con el código "01". */
    public boolean isSuccessful() {
        return mensaje != null && "01".equals(mensaje.getCodigo());
    }
}
