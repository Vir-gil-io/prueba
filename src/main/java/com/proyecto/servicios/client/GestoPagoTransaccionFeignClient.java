package com.proyecto.servicios.client;

import com.proyecto.servicios.config.GestoPagoServiceClientConfiguration;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;

import java.util.Map;

/**
 * Cliente Feign de las ventas de GestoPago. El cuerpo es {@code application/x-www-form-urlencoded}
 * con {@code random} y {@code signed} (la carga cifrada); viaja en el cuerpo y no en la URL para que
 * no quede en logs de proxies. Los timeouts propios ({@code gestoPagoTransaccion}) son mayores que
 * los del catálogo porque el proveedor puede tardar hasta 62 s en responder una venta. La URL propia
 * ({@code gestopago.transaccion.url}) permite enviar las ventas al simulador sin mover el catálogo.
 */
@FeignClient(
        name = "gestoPagoTransaccion",
        url = "${gestopago.transaccion.url}",
        configuration = GestoPagoServiceClientConfiguration.class
)
public interface GestoPagoTransaccionFeignClient {

    @PostMapping(value = "/sistema/service/sendTx.do",
            consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE, produces = MediaType.TEXT_XML_VALUE)
    String sendTx(Map<String, ?> formulario);

    @PostMapping(value = "/sistema/service/confirmTx.do",
            consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE, produces = MediaType.TEXT_XML_VALUE)
    String confirmTx(Map<String, ?> formulario);
}
