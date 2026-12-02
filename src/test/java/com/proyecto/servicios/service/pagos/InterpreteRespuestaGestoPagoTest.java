package com.proyecto.servicios.service.pagos;

import com.proyecto.servicios.enums.EstatusPago;
import com.proyecto.servicios.repositorys.pagos.PagoServicioRepository;
import com.proyecto.servicios.service.pagos.InterpreteRespuestaGestoPago.Dictamen;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static com.proyecto.servicios.enums.OperacionGestoPago.CONFIRM_TX;
import static com.proyecto.servicios.enums.OperacionGestoPago.SEND_TX;
import static com.proyecto.servicios.service.pagos.DatosPago.respondida;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InterpreteRespuestaGestoPagoTest {

    private static final Long PAGO = 100L;

    @Mock
    private PagoServicioRepository pagoRepository;

    private InterpreteRespuestaGestoPago interprete;

    @BeforeEach
    void setUp() {
        interprete = new InterpreteRespuestaGestoPago(pagoRepository);
    }

    @Test
    void sendTxExitosoConAutorizacionEsAplicado() {
        assertThat(interprete.dictaminar(SEND_TX, respondida("01", "100024988", "291437188"), PAGO))
                .isEqualTo(Dictamen.APLICADO);
    }

    @Test
    void sendTxExitosoSinAutorizacionNoSeDaPorAplicado() {
        assertThat(interprete.dictaminar(SEND_TX, respondida("01", "-1", null), PAGO)).isEqualTo(Dictamen.INDETERMINADO);
    }

    @Test
    void tiempoDeEsperaDelProveedorOFallaSinCertezaNuncaSeAsumeComoRechazo() {
        assertThat(interprete.dictaminar(SEND_TX, respondida("82", "-1", null), PAGO)).isEqualTo(Dictamen.INDETERMINADO);
        assertThat(interprete.dictaminar(SEND_TX, DatosPago.sinConfirmar(), PAGO)).isEqualTo(Dictamen.INDETERMINADO);
        assertThat(interprete.dictaminar(CONFIRM_TX, DatosPago.sinConfirmar(), PAGO)).isEqualTo(Dictamen.INDETERMINADO);
    }

    @Test
    void errorDeNegocioOSolicitudNoProcesadaPermitenReintegrar() {
        assertThat(interprete.dictaminar(SEND_TX, respondida("02", "-1", null), PAGO)).isEqualTo(Dictamen.RECHAZADO);
        assertThat(interprete.dictaminar(SEND_TX, DatosPago.noProcesada(), PAGO)).isEqualTo(Dictamen.NO_PROCESADO);
    }

    @Test
    void duplicadoDelProveedorSoloSeRechazaSiLaAutorizacionEsDeOtroPagoAplicado() {
        when(pagoRepository.existsByNumeroAutorizacionAndEstatusAndIdNot("100074211", EstatusPago.APLICADO, PAGO))
                .thenReturn(true, false);

        assertThat(interprete.dictaminar(SEND_TX, respondida("06", "100074211", "291620941"), PAGO))
                .isEqualTo(Dictamen.RECHAZADO);
        assertThat(interprete.dictaminar(SEND_TX, respondida("06", "100074211", "291620941"), PAGO))
                .isEqualTo(Dictamen.INDETERMINADO);
    }

    @Test
    void confirmTxAplicadaONoAplicada() {
        assertThat(interprete.dictaminar(CONFIRM_TX, respondida("06", "100024988", "291437188"), PAGO))
                .isEqualTo(Dictamen.APLICADO);
        assertThat(interprete.dictaminar(CONFIRM_TX, respondida("70", "0", "-1"), PAGO)).isEqualTo(Dictamen.RECHAZADO);
        assertThat(interprete.dictaminar(CONFIRM_TX, respondida("99", null, null), PAGO)).isEqualTo(Dictamen.INDETERMINADO);
    }
}
