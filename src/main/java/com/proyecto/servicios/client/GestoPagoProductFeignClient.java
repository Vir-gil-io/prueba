package com.proyecto.servicios.client;

import com.proyecto.servicios.config.GestoPagoServiceClientConfiguration;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Cliente Feign del servicio externo. La URL base sale de configuración; la ruta
 * se mantiene literal siguiendo la convención ya usada por {@code GestoPagoAuthClient}.
 */
@FeignClient(
        name = "gestoPagoProduct",
        url = "${gestopago.service.url}",
        configuration = GestoPagoServiceClientConfiguration.class
)
public interface GestoPagoProductFeignClient {

    @GetMapping(value = "/sistema/service/getProductList.do", produces = MediaType.TEXT_XML_VALUE)
    String getProductList();
}
