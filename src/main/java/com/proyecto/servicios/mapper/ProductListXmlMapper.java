package com.proyecto.servicios.mapper;

import com.proyecto.servicios.model.gestopago.ProductListResponse;
import jakarta.xml.bind.JAXBException;
import org.springframework.stereotype.Component;

/** Convierte el XML devuelto por GestoPago en el modelo de respuesta de la aplicación. */
@Component
public class ProductListXmlMapper extends XmlGestoPagoMapper<ProductListResponse> {

    public ProductListXmlMapper() throws JAXBException {
        super(ProductListResponse.class);
    }
}
