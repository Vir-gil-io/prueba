package com.proyecto.servicios.mapper;

import com.proyecto.servicios.client.exception.GestoPagoResponseException;
import jakarta.xml.bind.JAXBContext;
import jakarta.xml.bind.JAXBException;
import jakarta.xml.bind.Unmarshaller;
import org.springframework.util.StringUtils;

import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;
import java.io.StringReader;

/**
 * Base de los mappers de las respuestas XML de GestoPago.
 *
 * <p>El XML se lee con un {@link XMLInputFactory} que no procesa DTD ni entidades externas: una
 * respuesta manipulada no puede leer archivos del servidor ni provocar peticiones (XXE).</p>
 *
 * @param <T> modelo JAXB de la respuesta
 */
public abstract class XmlGestoPagoMapper<T> {

    private final JAXBContext jaxbContext;
    private final Class<T> tipo;
    private final XMLInputFactory fabricaXml;

    protected XmlGestoPagoMapper(Class<T> tipo) throws JAXBException {
        this.tipo = tipo;
        this.jaxbContext = JAXBContext.newInstance(tipo);
        this.fabricaXml = XMLInputFactory.newFactory();
        this.fabricaXml.setProperty(XMLInputFactory.SUPPORT_DTD, false);
        this.fabricaXml.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, false);
    }

    public T map(String xml) {
        if (!StringUtils.hasText(xml)) {
            throw new GestoPagoResponseException("GestoPago devolvió una respuesta XML vacía");
        }
        XMLStreamReader lector = null;
        try {
            lector = fabricaXml.createXMLStreamReader(new StringReader(xml.strip()));
            Unmarshaller unmarshaller = jaxbContext.createUnmarshaller();
            T respuesta = unmarshaller.unmarshal(lector, tipo).getValue();
            if (respuesta == null) {
                throw new GestoPagoResponseException("No fue posible procesar la respuesta de GestoPago");
            }
            return respuesta;
        } catch (JAXBException | XMLStreamException exception) {
            throw new GestoPagoResponseException("La respuesta de GestoPago no tiene el formato esperado", exception);
        } finally {
            cerrar(lector);
        }
    }

    private static void cerrar(XMLStreamReader lector) {
        if (lector != null) {
            try {
                lector.close();
            } catch (XMLStreamException ignorada) {
                // El lector trabaja sobre un String en memoria: no hay recursos externos que liberar.
            }
        }
    }
}
