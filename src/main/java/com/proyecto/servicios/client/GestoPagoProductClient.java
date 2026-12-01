package com.proyecto.servicios.client;

import com.proyecto.servicios.client.exception.GestoPagoAuthenticationException;
import com.proyecto.servicios.client.exception.GestoPagoIntegrationException;
import com.proyecto.servicios.config.GestoPagoProperties;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * Capa de integración. Oculta el cliente Feign al resto de la aplicación,
 * valida que la credencial exista y traduce cualquier error a excepciones de dominio.
 */
@Component
public class GestoPagoProductClient {

    private final GestoPagoProductFeignClient feignClient;
    private final GestoPagoExceptionMapper exceptionMapper;
    private final GestoPagoProperties properties;

    public GestoPagoProductClient(GestoPagoProductFeignClient feignClient,
                                  GestoPagoExceptionMapper exceptionMapper,
                                  GestoPagoProperties properties) {
        this.feignClient = feignClient;
        this.exceptionMapper = exceptionMapper;
        this.properties = properties;
    }

    /**
     * Obtiene el catálogo de productos en formato XML.
     *
     * @return XML crudo devuelto por GestoPago.
     * @throws GestoPagoIntegrationException si la credencial no está configurada o falla la invocación.
     */
    public String getProductList() {
        validarTokenConfigurado();
        try {
            return feignClient.getProductList();
        } catch (Exception exception) {
            throw exceptionMapper.map(exception);
        }
    }

    private void validarTokenConfigurado() {
        if (!StringUtils.hasText(properties.getService().getToken())) {
            throw new GestoPagoAuthenticationException("El token de GestoPago no está configurado");
        }
    }
}
