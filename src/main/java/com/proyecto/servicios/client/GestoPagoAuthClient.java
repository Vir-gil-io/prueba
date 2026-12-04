package com.proyecto.servicios.client;

import com.proyecto.servicios.model.gestopago.GestoPagoAuthResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;

import java.util.Map;

/**
 * Autenticación con GestoPago. Las credenciales viajan en el cuerpo como
 * {@code application/x-www-form-urlencoded}, como indica el proveedor; nunca en la URL, donde
 * quedarían en logs de proxies y en los mensajes de error de Feign.
 */
@FeignClient(name = "gestoPagoAuth", url = "${gestopago.auth.url}")
public interface GestoPagoAuthClient {

    /** @param credenciales {@code idDistribuidor}, {@code codigoDispositivo} y {@code password} */
    @PostMapping(value = "/sistema/app/jwt-gp/authenticate/", consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE)
    GestoPagoAuthResponse authenticate(Map<String, ?> credenciales);
}
