package com.proyecto.servicios.mapper;

import com.proyecto.servicios.model.gestopago.TransaccionResponse;
import jakarta.xml.bind.JAXBException;
import org.springframework.stereotype.Component;

import java.util.regex.Pattern;

/** Convierte el XML de sendTx/confirmTx en {@link TransaccionResponse}. */
@Component
public class TransaccionXmlMapper extends XmlGestoPagoMapper<TransaccionResponse> {

    private static final Pattern NODO_PIN = Pattern.compile("(?is)(<PIN>)(.*?)(</PIN>)");

    public TransaccionXmlMapper() throws JAXBException {
        super(TransaccionResponse.class);
    }

    /**
     * Copia del XML para la bitácora con el PIN enmascarado: el PIN es un valor canjeable que solo
     * debe conocer el cliente que lo compró.
     */
    public String paraBitacora(String xml) {
        return xml == null ? null : NODO_PIN.matcher(xml).replaceAll("$1****$3");
    }
}
