package com.proyecto.servicios.service.Impl;

import com.proyecto.servicios.client.GestoPagoTransaccionClient;
import com.proyecto.servicios.client.ResultadoTransaccionGestoPago;
import com.proyecto.servicios.config.OnboardingProperties;
import com.proyecto.servicios.entity.onboarding.Cuenta;
import com.proyecto.servicios.entity.pagos.PagoServicio;
import com.proyecto.servicios.entity.pagos.PagoServicio.RespuestaProveedor;
import com.proyecto.servicios.enums.EstatusPago;
import com.proyecto.servicios.enums.OperacionGestoPago;
import com.proyecto.servicios.mapper.PagoServicioMapper;
import com.proyecto.servicios.model.pagos.PagoServicioRequest;
import com.proyecto.servicios.model.pagos.VerificacionPagoRequest;
import com.proyecto.servicios.repositorys.pagos.PagoServicioRepository;
import com.proyecto.servicios.service.ConciliacionPagoService;
import com.proyecto.servicios.service.PagoServicioService.ResultadoPago;
import com.proyecto.servicios.service.exception.ClaveIdempotenciaReutilizadaException;
import com.proyecto.servicios.service.exception.PagoNoEncontradoException;
import com.proyecto.servicios.service.exception.PagoNoProcesadoException;
import com.proyecto.servicios.service.exception.PagoRechazadoException;
import com.proyecto.servicios.service.exception.PagosNoDisponiblesException;
import com.proyecto.servicios.service.pagos.DatosPago;
import com.proyecto.servicios.service.pagos.PagoCotizado;
import com.proyecto.servicios.service.pagos.ProcesadorResultadoPago;
import com.proyecto.servicios.service.pagos.RegistroPagoServicio;
import com.proyecto.servicios.service.pagos.RegistroPagoServicio.RegistroCargo;
import com.proyecto.servicios.service.pagos.ValidadorPagoServicio;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.Optional;

import static com.proyecto.servicios.service.pagos.DatosPago.CLAVE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PagoServicioServiceImplTest {

    private static final Integer CLIENTE = 1;

    @Mock
    private PagoServicioRepository pagoRepository;
    @Mock
    private ValidadorPagoServicio validador;
    @Mock
    private RegistroPagoServicio registroPago;
    @Mock
    private ProcesadorResultadoPago procesador;
    @Mock
    private GestoPagoTransaccionClient transaccionClient;
    @Mock
    private ConciliacionPagoService conciliacionPagoService;

    private PagoServicioServiceImpl service;
    private Cuenta cuenta;
    private PagoServicio pago;
    private PagoServicioRequest solicitud;

    @BeforeEach
    void setUp() {
        service = new PagoServicioServiceImpl(pagoRepository, validador, registroPago, procesador, transaccionClient,
                conciliacionPagoService, new PagoServicioMapper(),
                new OnboardingProperties(BigDecimal.ZERO, "America/Mexico_City"));
        cuenta = DatosPago.cuenta(CLIENTE, "388.01");
        pago = DatosPago.pagoPendiente(cuenta);
        solicitud = DatosPago.solicitudServicio("601.99");
    }

    @Test
    void pagoAplicadoRecorreValidacionCargoEnvioYResultado() {
        prepararEnvio(DatosPago.respondida("01", "100074211", "291620941"));
        when(procesador.procesar(eq(100L), eq(OperacionGestoPago.SEND_TX), any())).thenAnswer(invocacion -> {
            pago.aplicar("100074211", 291620941L, null, null, new RespuestaProveedor("01", "ok"), DatosPago.ahora());
            return pago;
        });

        ResultadoPago resultado = service.pagar(solicitud, DatosPago.usuario(CLIENTE));

        assertThat(resultado.repetido()).isFalse();
        assertThat(resultado.mensaje()).isEqualTo("Pago aplicado");
        assertThat(resultado.pago().estatus()).isEqualTo(EstatusPago.APLICADO);
        assertThat(resultado.pago().numeroAutorizacion()).isEqualTo("100074211");
        assertThat(resultado.pago().total()).isEqualByComparingTo("611.99");
        assertThat(resultado.pago().telefono()).as("el teléfono fijo del proveedor no es dato del cliente").isNull();
    }

    @Test
    void sinCertezaDelProveedorDevuelveElPagoEnVerificacion() {
        prepararEnvio(DatosPago.sinConfirmar());
        when(procesador.procesar(eq(100L), eq(OperacionGestoPago.SEND_TX), any())).thenAnswer(invocacion -> {
            pago.programarVerificacion(pago.getFechaEnvio().plusSeconds(62), null);
            return pago;
        });

        ResultadoPago resultado = service.pagar(solicitud, DatosPago.usuario(CLIENTE));

        assertThat(resultado.pago().estatus()).isEqualTo(EstatusPago.EN_VERIFICACION);
        assertThat(resultado.mensaje()).contains("verificación").contains("retenido");
    }

    @Test
    void rechazoDelProveedorInformaElReintegroSinExponerSuTexto() {
        prepararEnvio(DatosPago.respondida("02", "-1", null));
        when(procesador.procesar(eq(100L), eq(OperacionGestoPago.SEND_TX), any())).thenAnswer(invocacion -> {
            pago.rechazar(new RespuestaProveedor("02", "Saldo insuficiente"), DatosPago.ahora());
            return pago;
        });

        assertThatThrownBy(() -> service.pagar(solicitud, DatosPago.usuario(CLIENTE)))
                .isInstanceOf(PagoRechazadoException.class)
                .hasMessageContaining("folio 100")
                .hasMessageContaining("reintegró")
                .hasMessageNotContaining("Saldo insuficiente");
    }

    @Test
    void fallaTecnicaSinProcesarResponde502ConElReintegro() {
        prepararEnvio(DatosPago.noProcesada());
        when(procesador.procesar(eq(100L), eq(OperacionGestoPago.SEND_TX), any())).thenAnswer(invocacion -> {
            pago.rechazar(new RespuestaProveedor(null, "HTTP 403"), DatosPago.ahora());
            return pago;
        });

        assertThatThrownBy(() -> service.pagar(solicitud, DatosPago.usuario(CLIENTE)))
                .isInstanceOf(PagoNoProcesadoException.class)
                .hasMessageNotContaining("403");
    }

    @Test
    void unaFallaInesperadaDespuesDelCargoDejaElPagoPendienteParaConciliar() {
        prepararEnvio(DatosPago.sinConfirmar());
        when(transaccionClient.enviar(any())).thenThrow(new IllegalStateException("falla inesperada"));

        ResultadoPago resultado = service.pagar(solicitud, DatosPago.usuario(CLIENTE));

        assertThat(resultado.pago().estatus()).isEqualTo(EstatusPago.PENDIENTE);
        assertThat(resultado.mensaje()).contains("verificación");
        verifyNoInteractions(procesador);
    }

    @Test
    void laMismaClaveConLosMismosDatosDevuelveElPagoOriginalSinCobrar() {
        pago.aplicar("100074211", 1L, null, null, null, DatosPago.ahora());
        when(pagoRepository.findByClienteIdAndClaveIdempotencia(CLIENTE, CLAVE)).thenReturn(Optional.of(pago));

        ResultadoPago resultado = service.pagar(solicitud, DatosPago.usuario(CLIENTE));

        assertThat(resultado.repetido()).isTrue();
        assertThat(resultado.pago().id()).isEqualTo(100L);
        verifyNoInteractions(validador, registroPago, procesador);
        verify(transaccionClient, never()).enviar(any());
    }

    @Test
    void laMismaClaveConOtrosDatosEsConflicto() {
        when(pagoRepository.findByClienteIdAndClaveIdempotencia(CLIENTE, CLAVE)).thenReturn(Optional.of(pago));

        assertThatThrownBy(() -> service.pagar(DatosPago.solicitudServicio("999.00"), DatosPago.usuario(CLIENTE)))
                .isInstanceOf(ClaveIdempotenciaReutilizadaException.class);
    }

    @Test
    void peticionesSimultaneasConLaMismaClaveSeResuelvenConLaRestriccionUnica() {
        when(pagoRepository.findByClienteIdAndClaveIdempotencia(CLIENTE, CLAVE))
                .thenReturn(Optional.empty(), Optional.of(pago));
        when(transaccionClient.configurado()).thenReturn(true);
        PagoCotizado cotizado = cotizado();
        when(validador.validar(solicitud)).thenReturn(cotizado);
        when(registroPago.registrarCargo(eq(solicitud), eq(cotizado), any())).thenThrow(new DataIntegrityViolationException(
                "duplicado", new SQLException("violates unique constraint \"uq_pagos_servicio_idempotencia\"")));

        ResultadoPago resultado = service.pagar(solicitud, DatosPago.usuario(CLIENTE));

        assertThat(resultado.repetido()).isTrue();
        verify(transaccionClient, never()).enviar(any());
    }

    @Test
    void sinCredencialesDeGestoPagoNoSeCobraNada() {
        when(transaccionClient.configurado()).thenReturn(false);

        assertThatThrownBy(() -> service.pagar(solicitud, DatosPago.usuario(CLIENTE)))
                .isInstanceOf(PagosNoDisponiblesException.class)
                .hasMessageContaining("no se realizó ningún cargo");
        verifyNoInteractions(validador, registroPago);
    }

    @Test
    void verificarSoloConciliaPagosPropiosSinResultado() {
        when(pagoRepository.findByIdAndClienteId(100L, CLIENTE)).thenReturn(Optional.of(pago));

        ResultadoPago resultado = service.verificar(new VerificacionPagoRequest(100L), DatosPago.usuario(CLIENTE));

        verify(conciliacionPagoService).conciliar(100L);
        assertThat(resultado.mensaje()).contains("sigue en verificación");

        when(pagoRepository.findByIdAndClienteId(100L, 2)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.verificar(new VerificacionPagoRequest(100L), DatosPago.usuario(2)))
                .isInstanceOf(PagoNoEncontradoException.class);
    }

    private void prepararEnvio(ResultadoTransaccionGestoPago respuesta) {
        when(transaccionClient.configurado()).thenReturn(true);
        PagoCotizado cotizado = cotizado();
        when(validador.validar(solicitud)).thenReturn(cotizado);
        when(registroPago.registrarCargo(eq(solicitud), eq(cotizado), any())).thenReturn(new RegistroCargo(pago, true));
        when(transaccionClient.enviar(any())).thenReturn(respuesta);
    }

    private static PagoCotizado cotizado() {
        return new PagoCotizado(DatosPago.productoServicio(), new BigDecimal("601.99"), new BigDecimal("10.00"),
                new BigDecimal("611.99"), "1111111111", "25720381", DatosPago.propiedades().ventanaDuplicadoServicio());
    }
}
