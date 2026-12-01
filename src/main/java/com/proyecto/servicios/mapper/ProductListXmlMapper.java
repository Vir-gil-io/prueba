package com.proyecto.servicios.mapper;

import com.proyecto.servicios.client.exception.GestoPagoResponseException;
import com.proyecto.servicios.model.gestopago.ProductListResponse;
import jakarta.xml.bind.JAXBContext;
import jakarta.xml.bind.JAXBException;
import jakarta.xml.bind.Unmarshaller;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.io.StringReader;

/** Convierte el XML devuelto por GestoPago en el modelo de respuesta de la aplicación. */
@Component
public class ProductListXmlMapper {

    private final JAXBContext jaxbContext;

    public ProductListXmlMapper() throws JAXBException {
        this.jaxbContext = JAXBContext.newInstance(ProductListResponse.class);
    }

    public ProductListResponse map(String xml) {
        if (!StringUtils.hasText(xml)) {
            throw new GestoPagoResponseException("GestoPago devolvió una respuesta XML vacía");
        }
        try {
            Unmarshaller unmarshaller = jaxbContext.createUnmarshaller();
            ProductListResponse response = (ProductListResponse) unmarshaller.unmarshal(new StringReader(xml));
            if (response == null) {
                throw new GestoPagoResponseException("No fue posible procesar la respuesta de GestoPago");
            }
            return response;
        } catch (JAXBException exception) {
            throw new GestoPagoResponseException("La respuesta de GestoPago no tiene el formato esperado", exception);
        }
    }
}
