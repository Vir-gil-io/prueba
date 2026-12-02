package com.proyecto.servicios.client;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.proyecto.servicios.client.exception.GestoPagoIntegrationException;
import com.proyecto.servicios.client.exception.GestoPagoResponseException;
import com.proyecto.servicios.config.GestoPagoProperties;
import com.proyecto.servicios.enums.OperacionGestoPago;
import com.proyecto.servicios.enums.ResultadoInvocacion;
import com.proyecto.servicios.mapper.TransaccionXmlMapper;
import com.proyecto.servicios.model.gestopago.SolicitudTransaccionGestoPago;
import com.proyecto.servicios.model.gestopago.TransaccionResponse;
import feign.FeignException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.time.Clock;
import java.util.Map;
import java.util.function.Function;

/**
 * Capa de integración de las ventas de GestoPago ({@code sendTx.do} y {@code confirmTx.do}).
 *
 * <p>Arma la carga JSON, la cifra, invoca al proveedor una sola vez (sin reintentos) y clasifica lo
 * ocurrido en {@link ResultadoInvocacion}. No lanza excepciones por fallas de red o del proveedor:
 * la decisión de negocio (aplicar, reintegrar o conciliar) le corresponde al servicio.</p>
 *
 * <p>En el log solo quedan la operación, el UPC, el código del proveedor y la duración; nunca el
 * token, la carga (cifrada o no), el teléfono, la referencia, el PIN ni el XML.</p>
 */
@Slf4j
@Component
public class GestoPagoTransaccionClient {

    private static final int MAXIMO_RESPUESTA_BITACORA = 4000;

    private final GestoPagoTransaccionFeignClient feignClient;
    private final CifradorGestoPago cifrador;
    private final TransaccionXmlMapper xmlMapper;
    private final GestoPagoExceptionMapper exceptionMapper;
    private final GestoPagoProperties properties;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    public GestoPagoTransaccionClient(GestoPagoTransaccionFeignClient feignClient,
                                      CifradorGestoPago cifrador,
                                      TransaccionXmlMapper xmlMapper,
                                      GestoPagoExceptionMapper exceptionMapper,
                                      GestoPagoProperties properties,
                                      ObjectMapper objectMapper,
                                      Clock clock) {
        this.feignClient = feignClient;
        this.cifrador = cifrador;
        this.xmlMapper = xmlMapper;
        this.exceptionMapper = exceptionMapper;
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.clock = clock;
    }

    /** {@code true} si el token Bearer y las llaves de cifrado están configurados. */
    public boolean configurado() {
        return StringUtils.hasText(properties.getService().getToken()) && cifrador.configurado();
    }

    public ResultadoTransaccionGestoPago enviar(SolicitudTransaccionGestoPago solicitud) {
        return invocar(OperacionGestoPago.SEND_TX, solicitud, feignClient::sendTx);
    }

    public ResultadoTransaccionGestoPago confirmar(SolicitudTransaccionGestoPago solicitud) {
        return invocar(OperacionGestoPago.CONFIRM_TX, solicitud, feignClient::confirmTx);
    }

    private ResultadoTransaccionGestoPago invocar(OperacionGestoPago operacion,
                                                  SolicitudTransaccionGestoPago solicitud,
                                                  Function<Map<String, ?>, String> llamada) {
        String json = serializar(solicitud);
        Map<String, String> formulario = Map.of(
                "random", String.valueOf(clock.millis()),
                "signed", cifrador.cifrar(json));

        log.info("GestoPago {} iniciado: upc={}", operacion, solicitud.upc());
        long inicio = System.nanoTime();
        String xml;
        try {
            xml = llamada.apply(formulario);
        } catch (Exception exception) {
            return fallaDeInvocacion(operacion, solicitud, json, exception, milisDesde(inicio));
        }
        long duracion = milisDesde(inicio);

        try {
            TransaccionResponse respuesta = xmlMapper.map(xml);
            log.info("GestoPago {} finalizado: upc={} codigo={} en {} ms",
                    operacion, solicitud.upc(), respuesta.codigo(), duracion);
            return new ResultadoTransaccionGestoPago(ResultadoInvocacion.RESPONDIDA, respuesta, json,
                    paraBitacora(xml), 200, null, duracion);
        } catch (GestoPagoResponseException exception) {
            log.warn("GestoPago {} respondió un XML que no se pudo interpretar: upc={} en {} ms",
                    operacion, solicitud.upc(), duracion);
            return new ResultadoTransaccionGestoPago(ResultadoInvocacion.SIN_CONFIRMAR, null, json,
                    paraBitacora(xml), 200, exception.getMessage(), duracion);
        }
    }

    private ResultadoTransaccionGestoPago fallaDeInvocacion(OperacionGestoPago operacion,
                                                           SolicitudTransaccionGestoPago solicitud,
                                                           String json, Exception exception, long duracion) {
        ResultadoInvocacion resultado = exceptionMapper.solicitudNoProcesada(exception)
                ? ResultadoInvocacion.NO_PROCESADA : ResultadoInvocacion.SIN_CONFIRMAR;
        GestoPagoIntegrationException error = exceptionMapper.map(exception);
        log.warn("GestoPago {} sin respuesta exitosa: upc={} resultado={} causa={} en {} ms",
                operacion, solicitud.upc(), resultado, error.getClass().getSimpleName(), duracion);
        String cuerpoError = exception instanceof FeignException feignException ? feignException.contentUTF8() : null;
        return new ResultadoTransaccionGestoPago(resultado, null, json, paraBitacora(cuerpoError),
                exceptionMapper.statusHttp(exception), error.getMessage(), duracion);
    }

    private String serializar(SolicitudTransaccionGestoPago solicitud) {
        try {
            return objectMapper.writeValueAsString(solicitud);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("No fue posible serializar la solicitud para GestoPago", e);
        }
    }

    private String paraBitacora(String cuerpo) {
        if (!StringUtils.hasText(cuerpo)) {
            return null;
        }
        String enmascarado = xmlMapper.paraBitacora(cuerpo);
        return enmascarado.length() > MAXIMO_RESPUESTA_BITACORA
                ? enmascarado.substring(0, MAXIMO_RESPUESTA_BITACORA) : enmascarado;
    }

    private static long milisDesde(long inicioNanos) {
        return (System.nanoTime() - inicioNanos) / 1_000_000;
    }
}
