package com.proyecto.servicios.service.Impl;

import com.proyecto.servicios.config.OnboardingProperties;
import com.proyecto.servicios.entity.onboarding.Cliente;
import com.proyecto.servicios.entity.onboarding.Cuenta;
import com.proyecto.servicios.enums.EstatusCuenta;
import com.proyecto.servicios.mapper.CuentaMapper;
import com.proyecto.servicios.model.onboarding.ActualizacionCuentaRequest;
import com.proyecto.servicios.model.onboarding.CrearCuentaRequest;
import com.proyecto.servicios.model.onboarding.CuentaResponse;
import com.proyecto.servicios.onboarding.DatosPrueba;
import com.proyecto.servicios.repositorys.onboarding.ClienteRepository;
import com.proyecto.servicios.repositorys.onboarding.CuentaRepository;
import com.proyecto.servicios.service.GeneradorNumeroCuenta;
import com.proyecto.servicios.service.exception.ClienteInactivoException;
import com.proyecto.servicios.service.exception.ClienteNoEncontradoException;
import com.proyecto.servicios.service.exception.CuentaNoEncontradaException;
import com.proyecto.servicios.service.exception.OperacionNoPermitidaException;
import com.proyecto.servicios.service.exception.ValidacionException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CuentaServiceImplTest {

    @Mock
    private CuentaRepository cuentaRepository;
    @Mock
    private ClienteRepository clienteRepository;
    @Mock
    private GeneradorNumeroCuenta generadorNumeroCuenta;

    private CuentaServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new CuentaServiceImpl(cuentaRepository, clienteRepository, new CuentaMapper(), generadorNumeroCuenta,
                new OnboardingProperties(new BigDecimal("500.00"), "America/Mexico_City"));
    }

    @Test
    void abrirCuentaUsaElSaldoDelSistemaYQuedaActiva() {
        when(generadorNumeroCuenta.generarUnico()).thenReturn("1234567897");

        CuentaResponse cuenta = service.abrirCuenta(DatosPrueba.cliente(1), null);

        ArgumentCaptor<Cuenta> guardada = ArgumentCaptor.forClass(Cuenta.class);
        verify(cuentaRepository).save(guardada.capture());
        assertThat(guardada.getValue().getEstatus()).isEqualTo(EstatusCuenta.ACTIVA);
        assertThat(guardada.getValue().getSaldo()).isEqualByComparingTo("500.00");
        assertThat(cuenta.numeroCuenta()).isEqualTo("1234567897");
        assertThat(cuenta.clienteId()).isEqualTo(1);
    }

    @Test
    void abrirCuentaParaClienteInactivoNoEstaPermitido() {
        Cliente cliente = DatosPrueba.cliente(1);
        cliente.darDeBaja(OffsetDateTime.now());

        assertThatThrownBy(() -> service.abrirCuenta(cliente, null)).isInstanceOf(ClienteInactivoException.class);
        verify(cuentaRepository, never()).save(any());
    }

    @Test
    void abrirCuentaConSaldoNegativoEsInvalido() {
        assertThatThrownBy(() -> service.abrirCuenta(DatosPrueba.cliente(1), new BigDecimal("-1.00")))
                .isInstanceOf(ValidacionException.class)
                .hasMessageContaining("negativo");
    }

    @Test
    void crearCuentaParaClienteInexistente() {
        when(clienteRepository.findById(9)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.crear(new CrearCuentaRequest(9, null)))
                .isInstanceOf(ClienteNoEncontradoException.class);
    }

    @Test
    void consultarSaldoDeCuentaInexistente() {
        when(cuentaRepository.consultarSaldo("0000000000")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.consultarSaldo("0000000000")).isInstanceOf(CuentaNoEncontradaException.class);
    }

    @Test
    void buscarCuentasDeClienteInexistente() {
        when(clienteRepository.existsById(9)).thenReturn(false);

        assertThatThrownBy(() -> service.buscar(9, null, 0, 20)).isInstanceOf(ClienteNoEncontradoException.class);
    }

    @Test
    void unaCuentaCanceladaNoCambiaDeEstatus() {
        Cuenta cuenta = DatosPrueba.cuenta(DatosPrueba.cliente(1), EstatusCuenta.CANCELADA, "0.00");
        when(cuentaRepository.findByNumeroCuenta("1234567897")).thenReturn(Optional.of(cuenta));

        assertThatThrownBy(() -> service.actualizar("1234567897", new ActualizacionCuentaRequest(EstatusCuenta.ACTIVA, null, null)))
                .isInstanceOf(OperacionNoPermitidaException.class);
    }

    @Test
    void noSeActivaLaCuentaDeUnClienteInactivo() {
        Cliente cliente = DatosPrueba.cliente(1);
        cliente.darDeBaja(OffsetDateTime.now());
        Cuenta cuenta = DatosPrueba.cuenta(cliente, EstatusCuenta.INACTIVA, "0.00");
        when(cuentaRepository.findByNumeroCuenta("1234567897")).thenReturn(Optional.of(cuenta));

        assertThatThrownBy(() -> service.actualizar("1234567897", new ActualizacionCuentaRequest(EstatusCuenta.ACTIVA, null, null)))
                .isInstanceOf(ClienteInactivoException.class);
        assertThat(cuenta.getEstatus()).isEqualTo(EstatusCuenta.INACTIVA);
    }

    @Test
    void noSeCancelaUnaCuentaConSaldo() {
        Cuenta cuenta = DatosPrueba.cuenta(DatosPrueba.cliente(1), EstatusCuenta.ACTIVA, "10.00");
        when(cuentaRepository.findByNumeroCuenta("1234567897")).thenReturn(Optional.of(cuenta));

        assertThatThrownBy(() -> service.actualizar("1234567897", new ActualizacionCuentaRequest(EstatusCuenta.CANCELADA, null, null)))
                .isInstanceOf(OperacionNoPermitidaException.class)
                .hasMessageContaining("saldo");
    }

    @Test
    void bloquearUnaCuentaActiva() {
        Cuenta cuenta = DatosPrueba.cuenta(DatosPrueba.cliente(1), EstatusCuenta.ACTIVA, "10.00");
        when(cuentaRepository.findByNumeroCuenta("1234567897")).thenReturn(Optional.of(cuenta));

        CuentaResponse respuesta = service.actualizar("1234567897", new ActualizacionCuentaRequest(EstatusCuenta.BLOQUEADA, null, null));

        assertThat(respuesta.estatus()).isEqualTo(EstatusCuenta.BLOQUEADA);
        verify(cuentaRepository).saveAndFlush(cuenta);
    }

    @Test
    void elMismoEstatusNoGeneraEscritura() {
        Cuenta cuenta = DatosPrueba.cuenta(DatosPrueba.cliente(1), EstatusCuenta.ACTIVA, "10.00");
        when(cuentaRepository.findByNumeroCuenta("1234567897")).thenReturn(Optional.of(cuenta));

        service.actualizar("1234567897", new ActualizacionCuentaRequest(EstatusCuenta.ACTIVA, null, null));

        verify(cuentaRepository, never()).saveAndFlush(any());
    }

    @Test
    void laBajaDelClienteInactivaSoloSusCuentasActivas() {
        Cuenta activa = DatosPrueba.cuenta(DatosPrueba.cliente(1), EstatusCuenta.ACTIVA, "10.00");
        when(cuentaRepository.findByCliente_IdAndEstatusIn(1, Set.of(EstatusCuenta.ACTIVA))).thenReturn(List.of(activa));

        service.inactivarCuentasDeCliente(1);

        assertThat(activa.getEstatus()).isEqualTo(EstatusCuenta.INACTIVA);
    }
}
