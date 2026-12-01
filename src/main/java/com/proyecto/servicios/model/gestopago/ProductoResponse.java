package com.proyecto.servicios.model.gestopago;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlAttribute;
import jakarta.xml.bind.annotation.XmlElement;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/** Elemento {@code <producto>} del catálogo devuelto por {@code getProductList.do}. */
@Data
@NoArgsConstructor
@XmlAccessorType(XmlAccessType.FIELD)
public class ProductoResponse {

    @XmlAttribute(name = "servicio")
    private String servicio;

    @XmlAttribute(name = "producto")
    private String producto;

    @XmlAttribute(name = "idServicio")
    private Integer idServicio;

    @XmlAttribute(name = "idProducto")
    private Integer idProducto;

    @XmlAttribute(name = "idCatTipoServicio")
    private Integer idCatTipoServicio;

    @XmlAttribute(name = "tipoFront")
    private Integer tipoFront;

    @XmlAttribute(name = "hasDigitoVerificador")
    private Boolean hasDigitoVerificador;

    @XmlAttribute(name = "tipoReferencia")
    private String tipoReferencia;

    @XmlAttribute(name = "precio")
    private BigDecimal precio;

    @XmlAttribute(name = "showAyuda")
    private Boolean showAyuda;

    @XmlElement(name = "legend")
    private String legend;

    @XmlAttribute(name = "urlLogo")
    private String urlLogo;
}
