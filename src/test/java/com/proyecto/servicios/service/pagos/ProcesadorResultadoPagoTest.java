package com.proyecto.servicios.service.pagos;

import com.proyecto.servicios.client.ResultadoTransaccionGestoPago;
import com.proyecto.servicios.entity.onboarding.Cuenta;
import com.proyecto.servicios.entity.pagos.BitacoraGestoPago;
import com.proyecto.servicios.entity.pagos.MovimientoCuenta;
import com.proyecto.servicios.entity.pagos.PagoServicio;
import com.proyecto.servicios.enums.EstatusPago;
import com.proyecto.servicios.enums.OperacionGestoPago;
import com.proyecto.servicios.enums.TipoMovimiento;
import com.proyecto.servicios.repositorys.onboarding.CuentaRepository;
import com.proyecto.servicios.repositorys.pagos.BitacoraGestoPagoRepository;
import com.proyecto.servicios.repositorys.pagos.MovimientoCuentaRepository;
import com.proyecto.servicios.repositorys.pagos.PagoServicioRepository;
import com.proyecto.servicios.service.correo.BandejaCorreo;
import com.proyecto.servicios.service.pagos.InterpreteRespuestaGestoPago.Dictamen;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProcesadorResultadoPagoTest {

    @Mock
    private PagoServicioRepository pagoRepository;
    @Mock
    private CuentaRepository cuentaRepository;
    @Mock
    private MovimientoCuentaRepository movimientoRepository;
    @Mock
    private BitacoraGestoPagoRepository bitacoraRepository;
    @Mock
    private InterpreteRespuestaGestoPago interprete;
    @Mock
    private BandejaCorreo bandejaCorreo;

    private ProcesadorResultadoPago procesador;
    private Cuenta cuenta;
    private PagoServicio pago;

    @BeforeEach
    void setUp() {
        procesador = new ProcesadorResultadoPago(pagoRepository, cuentaRepository, movimientoRepository,
                bitacoraRepository, interprete, bandejaCorreo, DatosPago.propiedades(), DatosPago.RELOJ);
        cuenta = DatosPago.cuenta(1, "388.01");
        pago = DatosPago.pagoPendiente(cuenta);
        lenient().when(pagoRepository.bloquearPorId(100L)).thenReturn(Optional.of(pago));
        lenient().when(cuentaRepository.bloquearPorId(10L)).thenReturn(Optional.of(cuenta));
    }

    @Test
    void aplicadoGuardaAutorizacionYPinSinTocarElSaldo() {
        ResultadoTransaccionGestoPago resultado = DatosPago.respondida("01", "100074211", "291620941");
        resultado.respuesta().getMensaje().setPin("40919958");
        when(interprete.dictaminar(OperacionGestoPago.SEND_TX, resultado, 100L)).thenReturn(Dictamen.APLICADO);

        procesador.procesar(100L, OperacionGestoPago.SEND_TX, resultado);

        assertThat(pago.getEstatus()).isEqualTo(EstatusPago.APLICADO);
        assertThat(pago.getNumeroAutorizacion()).isEqualTo("100074211");
        assertThat(pago.getIdTransaccionProveedor()).isEqualTo(291620941L);
        assertThat(pago.getPin()).isEqualTo("40919958");
        assertThat(pago.getFechaResolucion()).isEqualTo(DatosPago.ahora());
        assertThat(cuenta.getSaldo()).isEqualByComparingTo("388.01");
        verify(bitacoraRepository).save(any(BitacoraGestoPago.class));
        verify(movimientoRepository, never()).save(any());
    }

    @Test
    void pagoAplicadoEncolaComprobante() {
        ResultadoTransaccionGestoPago resultado = DatosPago.respondida("01", "100074211", "291620941");
        when(interprete.dictaminar(OperacionGestoPago.SEND_TX, resultado, 100L)).thenReturn(Dictamen.APLICADO);

        procesador.procesar(100L, OperacionGestoPago.SEND_TX, resultado);

        verify(bandejaCorreo).encolarComprobante(pago);
    }

    @Test
    void pagoRechazadoNoEncolaComprobante() {
        ResultadoTransaccionGestoPago resultado = DatosPago.respondida("02", "-1", null);
        when(interprete.dictaminar(OperacionGestoPago.SEND_TX, resultado, 100L)).thenReturn(Dictamen.RECHAZADO);

        procesador.procesar(100L, OperacionGestoPago.SEND_TX, resultado);

        verifyNoInteractions(bandejaCorreo);
    }

    @Test
    void rechazadoReintegraElTotalUnaSolaVez() {
        ResultadoTransaccionGestoPago resultado = DatosPago.respondida("02", "-1", null);
        when(interprete.dictaminar(OperacionGestoPago.SEND_TX, resultado, 100L)).thenReturn(Dictamen.RECHAZADO);

        procesador.procesar(100L, OperacionGestoPago.SEND_TX, resultado);

        assertThat(pago.getEstatus()).isEqualTo(EstatusPago.RECHAZADO);
        assertThat(pago.getCodigoRespuesta()).isEqualTo("02");
        assertThat(cuenta.getSaldo()).isEqualByComparingTo("1000.00");
        ArgumentCaptor<MovimientoCuenta> movimiento = ArgumentCaptor.forClass(MovimientoCuenta.class);
        verify(movimientoRepository).save(movimiento.capture());
        assertThat(movimiento.getValue().getTipo()).isEqualTo(TipoMovimiento.REINTEGRO);
        assertThat(movimiento.getValue().getSaldoResultante()).isEqualByComparingTo("1000.00");
    }

    @Test
    void noProcesadoGuardaElMotivoTecnicoYReintegra() {
        ResultadoTransaccionGestoPago resultado = DatosPago.noProcesada();
        when(interprete.dictaminar(OperacionGestoPago.SEND_TX, resultado, 100L)).thenReturn(Dictamen.NO_PROCESADO);

        procesador.procesar(100L, OperacionGestoPago.SEND_TX, resultado);

        assertThat(pago.getEstatus()).isEqualTo(EstatusPago.RECHAZADO);
        assertThat(pago.getCodigoRespuesta()).isNull();
        assertThat(pago.getMensajeRespuesta()).contains("HTTP 403");
        assertThat(cuenta.getSaldo()).isEqualByComparingTo("1000.00");
    }

    @Test
    void sinCertezaTrasSendTxEsperaLos62SegundosDelProveedorYRetieneElSaldo() {
        ResultadoTransaccionGestoPago resultado = DatosPago.sinConfirmar();
        when(interprete.dictaminar(OperacionGestoPago.SEND_TX, resultado, 100L)).thenReturn(Dictamen.INDETERMINADO);

        procesador.procesar(100L, OperacionGestoPago.SEND_TX, resultado);

        assertThat(pago.getEstatus()).isEqualTo(EstatusPago.EN_VERIFICACION);
        assertThat(pago.getFechaProximaVerificacion()).isEqualTo(pago.getFechaEnvio().plusSeconds(62));
        assertThat(cuenta.getSaldo()).isEqualByComparingTo("388.01");
        verify(cuentaRepository, never()).bloquearPorId(anyLong());
    }

    @Test
    void confirmTxSinCertezaDuplicaLaEsperaHastaElTope() {
        pago.setEstatus(EstatusPago.EN_VERIFICACION);
        pago.setIntentosVerificacion(2);
        ResultadoTransaccionGestoPago resultado = DatosPago.sinConfirmar();
        when(interprete.dictaminar(OperacionGestoPago.CONFIRM_TX, resultado, 100L)).thenReturn(Dictamen.INDETERMINADO);

        procesador.procesar(100L, OperacionGestoPago.CONFIRM_TX, resultado);

        assertThat(pago.getIntentosVerificacion()).isEqualTo(3);
        assertThat(pago.getFechaProximaVerificacion()).isEqualTo(DatosPago.ahora().plusSeconds(62 * 4));

        pago.setIntentosVerificacion(9);
        procesador.procesar(100L, OperacionGestoPago.CONFIRM_TX, resultado);
        assertThat(pago.getFechaProximaVerificacion()).isEqualTo(DatosPago.ahora().plusMinutes(30));
    }

    @Test
    void sinCertezaAlCierreDeLaVigenciaPasaAConciliacionManual() {
        pago.setEstatus(EstatusPago.EN_VERIFICACION);
        pago.setFechaEnvio(DatosPago.ahora().minusHours(24));
        ResultadoTransaccionGestoPago resultado = DatosPago.sinConfirmar();
        when(interprete.dictaminar(OperacionGestoPago.CONFIRM_TX, resultado, 100L)).thenReturn(Dictamen.INDETERMINADO);

        procesador.procesar(100L, OperacionGestoPago.CONFIRM_TX, resultado);

        assertThat(pago.getEstatus()).isEqualTo(EstatusPago.CONCILIACION_MANUAL);
        assertThat(cuenta.getSaldo()).isEqualByComparingTo("388.01");
    }

    @Test
    void respuestaTardiaDeUnPagoYaResueltoSoloQuedaEnLaBitacora() {
        pago.setEstatus(EstatusPago.APLICADO);
        ResultadoTransaccionGestoPago resultado = DatosPago.respondida("70", "0", "-1");

        procesador.procesar(100L, OperacionGestoPago.CONFIRM_TX, resultado);

        assertThat(pago.getEstatus()).isEqualTo(EstatusPago.APLICADO);
        verify(bitacoraRepository).save(any(BitacoraGestoPago.class));
        verify(interprete, never()).dictaminar(any(), any(), any());
        verify(movimientoRepository, never()).save(any());
    }

    @Test
    void siYaExisteElReintegroNoSeRepite() {
        ResultadoTransaccionGestoPago resultado = DatosPago.respondida("02", "-1", null);
        when(interprete.dictaminar(OperacionGestoPago.SEND_TX, resultado, 100L)).thenReturn(Dictamen.RECHAZADO);
        when(movimientoRepository.existsByPago_IdAndTipo(100L, TipoMovimiento.REINTEGRO)).thenReturn(true);

        procesador.procesar(100L, OperacionGestoPago.SEND_TX, resultado);

        assertThat(cuenta.getSaldo()).isEqualByComparingTo("388.01");
        verify(movimientoRepository, never()).save(any());
    }
}
