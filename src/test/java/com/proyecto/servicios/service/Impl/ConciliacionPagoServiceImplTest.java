package com.proyecto.servicios.service.Impl;

import com.proyecto.servicios.client.GestoPagoTransaccionClient;
import com.proyecto.servicios.client.ResultadoTransaccionGestoPago;
import com.proyecto.servicios.entity.pagos.PagoServicio;
import com.proyecto.servicios.enums.EstatusPago;
import com.proyecto.servicios.enums.OperacionGestoPago;
import com.proyecto.servicios.mapper.PagoServicioMapper;
import com.proyecto.servicios.model.gestopago.SolicitudTransaccionGestoPago;
import com.proyecto.servicios.repositorys.pagos.PagoServicioRepository;
import com.proyecto.servicios.service.pagos.DatosPago;
import com.proyecto.servicios.service.pagos.ProcesadorResultadoPago;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ConciliacionPagoServiceImplTest {

    @Mock
    private PagoServicioRepository pagoRepository;
    @Mock
    private GestoPagoTransaccionClient transaccionClient;
    @Mock
    private ProcesadorResultadoPago procesador;

    private ConciliacionPagoServiceImpl service;
    private PagoServicio pago;

    @BeforeEach
    void setUp() {
        service = new ConciliacionPagoServiceImpl(pagoRepository, transaccionClient, procesador, new PagoServicioMapper(),
                DatosPago.propiedades(), DatosPago.RELOJ);
        pago = DatosPago.pagoPendiente(DatosPago.cuenta(1, "388.01"));
        pago.setEstatus(EstatusPago.EN_VERIFICACION);
        pago.setFechaEnvio(DatosPago.ahora().minusMinutes(5));
        pago.setFechaProximaVerificacion(DatosPago.ahora().minusMinutes(4));
    }

    @Test
    void confirmTxRepiteExactamenteLosParametrosDeSendTx() {
        when(pagoRepository.findById(100L)).thenReturn(Optional.of(pago));
        when(transaccionClient.configurado()).thenReturn(true);
        ResultadoTransaccionGestoPago respuesta = DatosPago.respondida("06", "100024988", "291437188");
        when(transaccionClient.confirmar(any())).thenReturn(respuesta);

        service.conciliar(100L);

        ArgumentCaptor<SolicitudTransaccionGestoPago> solicitud = ArgumentCaptor.forClass(SolicitudTransaccionGestoPago.class);
        verify(transaccionClient).confirmar(solicitud.capture());
        assertThat(solicitud.getValue()).isEqualTo(new SolicitudTransaccionGestoPago(205, 76, "1111111111",
                "20260615120000", "25720381", new BigDecimal("601.99"), "OBABCDEFGHIJKLM", "ONBOARDING"));
        verify(procesador).procesar(100L, OperacionGestoPago.CONFIRM_TX, respuesta);
    }

    @Test
    void noConsultaAntesDelPlazoDelProveedorNiPagosYaResueltos() {
        pago.setFechaProximaVerificacion(DatosPago.ahora().plusSeconds(30));
        when(pagoRepository.findById(100L)).thenReturn(Optional.of(pago));
        service.conciliar(100L);

        pago.setFechaProximaVerificacion(DatosPago.ahora().minusMinutes(1));
        pago.aplicar("1", 1L, null, null, null, DatosPago.ahora());
        service.conciliar(100L);

        verifyNoInteractions(transaccionClient, procesador);
    }

    @Test
    void vencidaLaVigenciaDeConfirmTxNoLaInvocaYPasaAConciliacionManual() {
        pago.setFechaEnvio(DatosPago.ahora().minusHours(25));
        when(pagoRepository.findById(100L)).thenReturn(Optional.of(pago));

        service.conciliar(100L);

        verify(procesador).enviarAConciliacionManual(100L);
        verify(transaccionClient, never()).confirmar(any());
    }

    @Test
    void unPagoConErrorNoDetieneLaConciliacionDeLosDemas() {
        when(pagoRepository.idsPorVerificar(eq(EstatusPago.SIN_RESULTADO), eq(DatosPago.ahora()), any(Pageable.class)))
                .thenReturn(List.of(1L, 100L));
        when(pagoRepository.findById(1L)).thenThrow(new IllegalStateException("fila dañada"));
        when(pagoRepository.findById(100L)).thenReturn(Optional.of(pago));
        when(transaccionClient.configurado()).thenReturn(true);
        when(transaccionClient.confirmar(any())).thenReturn(DatosPago.respondida("70", "0", "-1"));

        assertThat(service.conciliarPendientes()).isEqualTo(2);
        verify(procesador).procesar(eq(100L), eq(OperacionGestoPago.CONFIRM_TX), any());
        verify(procesador, never()).procesar(eq(1L), any(), any());
        verify(procesador, never()).enviarAConciliacionManual(anyLong());
    }
}
