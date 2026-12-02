package com.proyecto.servicios.client;

import feign.FeignException;
import feign.Request;
import feign.RetryableException;
import org.junit.jupiter.api.Test;

import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Solo es seguro reintegrar cuando hay certeza de que la venta no se procesó. */
class GestoPagoExceptionMapperTest {

    private static final Request PETICION = Request.create(Request.HttpMethod.POST,
            "https://gestopago.test/sistema/service/sendTx.do", Map.of(), new byte[0], StandardCharsets.UTF_8, null);

    private final GestoPagoExceptionMapper mapper = new GestoPagoExceptionMapper();

    @Test
    void conexionRechazadaOHostDesconocidoNoLleganAlProveedor() {
        assertThat(mapper.solicitudNoProcesada(retryable(new ConnectException("Connection refused")))).isTrue();
        assertThat(mapper.solicitudNoProcesada(retryable(new UnknownHostException("gestopago.test")))).isTrue();
    }

    @Test
    void http4xxSignificaQueElProveedorRechazoLaSolicitudSinProcesarla() {
        FeignException tokenExpirado = FeignException.errorStatus("sendTx", response(403));
        assertThat(mapper.solicitudNoProcesada(tokenExpirado)).isTrue();
        assertThat(mapper.statusHttp(tokenExpirado)).isEqualTo(403);
    }

    @Test
    void timeoutDeLecturaOErrorDelServidorNoDanCerteza() {
        assertThat(mapper.solicitudNoProcesada(retryable(new SocketTimeoutException("Read timed out")))).isFalse();
        assertThat(mapper.solicitudNoProcesada(FeignException.errorStatus("sendTx", response(502)))).isFalse();
        assertThat(mapper.solicitudNoProcesada(new IllegalStateException("desconocido"))).isFalse();
    }

    private static RetryableException retryable(Exception causa) {
        return new RetryableException(-1, causa.getMessage(), Request.HttpMethod.POST, causa, (Long) null, PETICION);
    }

    private static feign.Response response(int status) {
        return feign.Response.builder().status(status).reason("x").request(PETICION)
                .headers(Map.of()).body("{}", StandardCharsets.UTF_8).build();
    }
}
