package com.proyecto.servicios.service.Impl;

import com.proyecto.servicios.config.AbonosProperties;
import com.proyecto.servicios.config.OnboardingProperties;
import com.proyecto.servicios.entity.onboarding.Cliente;
import com.proyecto.servicios.entity.onboarding.Cuenta;
import com.proyecto.servicios.entity.pagos.MovimientoCuenta;
import com.proyecto.servicios.enums.EstatusCuenta;
import com.proyecto.servicios.enums.Rol;
import com.proyecto.servicios.enums.TipoMovimiento;
import com.proyecto.servicios.mapper.CuentaMapper;
import com.proyecto.servicios.model.onboarding.AbonoRequest;
import com.proyecto.servicios.model.onboarding.ActualizacionCuentaRequest;
import com.proyecto.servicios.model.onboarding.ConsultaCuentasRequest;
import com.proyecto.servicios.model.onboarding.ConsultaMovimientosRequest;
import com.proyecto.servicios.model.onboarding.CrearCuentaRequest;
import com.proyecto.servicios.model.onboarding.CuentaResponse;
import com.proyecto.servicios.model.onboarding.MovimientoResponse;
import com.proyecto.servicios.onboarding.DatosPrueba;
import com.proyecto.servicios.repositorys.onboarding.ClienteRepository;
import com.proyecto.servicios.repositorys.onboarding.CuentaRepository;
import com.proyecto.servicios.repositorys.pagos.MovimientoCuentaRepository;
import com.proyecto.servicios.security.UsuarioAutenticado;
import com.proyecto.servicios.service.GeneradorNumeroCuenta;
import com.proyecto.servicios.service.exception.ClaveIdempotenciaReutilizadaException;
import com.proyecto.servicios.service.exception.ClienteInactivoException;
import com.proyecto.servicios.service.exception.ClienteNoEncontradoException;
import com.proyecto.servicios.service.exception.CuentaNoEncontradaException;
import com.proyecto.servicios.service.exception.CuentaNoOperableException;
import com.proyecto.servicios.service.exception.MontoInvalidoException;
import com.proyecto.servicios.service.exception.OperacionNoPermitidaException;
import com.proyecto.servicios.service.exception.ValidacionException;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Root;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.AdditionalAnswers.returnsFirstArg;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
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
    @Mock
    private MovimientoCuentaRepository movimientoRepository;

    private CuentaServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new CuentaServiceImpl(cuentaRepository, clienteRepository, movimientoRepository, new CuentaMapper(),
                generadorNumeroCuenta, new OnboardingProperties(new BigDecimal("500.00"), "America/Mexico_City"),
                new AbonosProperties(new BigDecimal("50000.00")));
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
    void actualizarCuentaInexistenteEsNoEncontrada() {
        when(cuentaRepository.findByNumeroCuenta("0000000000")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.actualizar(new ActualizacionCuentaRequest("0000000000", EstatusCuenta.BLOQUEADA, null)))
                .isInstanceOf(CuentaNoEncontradaException.class);
    }

    @Test
    void consultarCuentasIncluyeElSaldoYUsaLaPaginacionSolicitada() {
        Cuenta cuenta = DatosPrueba.cuenta(DatosPrueba.cliente(1), EstatusCuenta.ACTIVA, "150.00");
        when(cuentaRepository.findAll(any(Specification.class), any(Pageable.class))).thenReturn(new PageImpl<>(List.of(cuenta)));

        var resultado = service.consultar(new ConsultaCuentasRequest("1234567897", null, null, 1, 10),
                new UsuarioAutenticado(1, null, "ejecutivo@banco.test", Rol.EJECUTIVO));

        ArgumentCaptor<Pageable> paginacion = ArgumentCaptor.forClass(Pageable.class);
        verify(cuentaRepository).findAll(any(Specification.class), paginacion.capture());
        assertThat(paginacion.getValue().getPageNumber()).isEqualTo(1);
        assertThat(paginacion.getValue().getPageSize()).isEqualTo(10);
        assertThat(resultado.contenido()).singleElement()
                .satisfies(c -> assertThat(c.saldo()).isEqualByComparingTo("150.00"));
    }

    @Test
    void unaCuentaCanceladaNoCambiaDeEstatus() {
        Cuenta cuenta = DatosPrueba.cuenta(DatosPrueba.cliente(1), EstatusCuenta.CANCELADA, "0.00");
        when(cuentaRepository.findByNumeroCuenta("1234567897")).thenReturn(Optional.of(cuenta));

        assertThatThrownBy(() -> service.actualizar(new ActualizacionCuentaRequest("1234567897", EstatusCuenta.ACTIVA, null)))
                .isInstanceOf(OperacionNoPermitidaException.class);
    }

    @Test
    void noSeActivaLaCuentaDeUnClienteInactivo() {
        Cliente cliente = DatosPrueba.cliente(1);
        cliente.darDeBaja(OffsetDateTime.now());
        Cuenta cuenta = DatosPrueba.cuenta(cliente, EstatusCuenta.INACTIVA, "0.00");
        when(cuentaRepository.findByNumeroCuenta("1234567897")).thenReturn(Optional.of(cuenta));

        assertThatThrownBy(() -> service.actualizar(new ActualizacionCuentaRequest("1234567897", EstatusCuenta.ACTIVA, null)))
                .isInstanceOf(ClienteInactivoException.class);
        assertThat(cuenta.getEstatus()).isEqualTo(EstatusCuenta.INACTIVA);
    }

    @Test
    void noSeCancelaUnaCuentaConSaldo() {
        Cuenta cuenta = DatosPrueba.cuenta(DatosPrueba.cliente(1), EstatusCuenta.ACTIVA, "10.00");
        when(cuentaRepository.findByNumeroCuenta("1234567897")).thenReturn(Optional.of(cuenta));

        assertThatThrownBy(() -> service.actualizar(new ActualizacionCuentaRequest("1234567897", EstatusCuenta.CANCELADA, null)))
                .isInstanceOf(OperacionNoPermitidaException.class)
                .hasMessageContaining("saldo");
    }

    @Test
    void bloquearUnaCuentaActiva() {
        Cuenta cuenta = DatosPrueba.cuenta(DatosPrueba.cliente(1), EstatusCuenta.ACTIVA, "10.00");
        when(cuentaRepository.findByNumeroCuenta("1234567897")).thenReturn(Optional.of(cuenta));

        CuentaResponse respuesta = service.actualizar(new ActualizacionCuentaRequest("1234567897", EstatusCuenta.BLOQUEADA, null));

        assertThat(respuesta.estatus()).isEqualTo(EstatusCuenta.BLOQUEADA);
        verify(cuentaRepository).saveAndFlush(cuenta);
    }

    @Test
    void elMismoEstatusNoGeneraEscritura() {
        Cuenta cuenta = DatosPrueba.cuenta(DatosPrueba.cliente(1), EstatusCuenta.ACTIVA, "10.00");
        when(cuentaRepository.findByNumeroCuenta("1234567897")).thenReturn(Optional.of(cuenta));

        service.actualizar(new ActualizacionCuentaRequest("1234567897", EstatusCuenta.ACTIVA, null));

        verify(cuentaRepository, never()).saveAndFlush(any());
    }

    @Test
    void laBajaDelClienteInactivaSoloSusCuentasActivas() {
        Cuenta activa = DatosPrueba.cuenta(DatosPrueba.cliente(1), EstatusCuenta.ACTIVA, "10.00");
        when(cuentaRepository.findByCliente_IdAndEstatusIn(1, Set.of(EstatusCuenta.ACTIVA))).thenReturn(List.of(activa));

        service.inactivarCuentasDeCliente(1);

        assertThat(activa.getEstatus()).isEqualTo(EstatusCuenta.INACTIVA);
    }

    // ------------------------------------------------------------------ abonos y movimientos

    private static final UsuarioAutenticado EJECUTIVO =
            new UsuarioAutenticado(7, null, "ejecutivo@banco.test", Rol.EJECUTIVO, "sid-e");
    private static final UsuarioAutenticado CLIENTE =
            new UsuarioAutenticado(20, 1, DatosPrueba.CORREO, Rol.CLIENTE, "sid-c");
    private static final String CLAVE = "3d1c2e9a-5b0d-4a8e-9f61-2c3d4e5f6a7b";

    @Test
    void abonoSumaAlSaldoYRegistraElMovimiento() {
        Cuenta cuenta = cuentaBloqueada(EstatusCuenta.ACTIVA, true, "100.00");
        when(movimientoRepository.saveAndFlush(any(MovimientoCuenta.class))).then(returnsFirstArg());

        MovimientoResponse abono = service.abonar(abono("50.00", "Depósito en ventanilla"), EJECUTIVO);

        assertThat(cuenta.getSaldo()).isEqualByComparingTo("150.00");
        ArgumentCaptor<MovimientoCuenta> guardado = ArgumentCaptor.forClass(MovimientoCuenta.class);
        verify(movimientoRepository).saveAndFlush(guardado.capture());
        MovimientoCuenta movimiento = guardado.getValue();
        assertThat(movimiento.getTipo()).isEqualTo(TipoMovimiento.ABONO);
        assertThat(movimiento.getSaldoResultante()).isEqualByComparingTo("150.00");
        assertThat(movimiento.getEjecutivoId()).isEqualTo(7);
        assertThat(movimiento.getPago()).isNull();
        assertThat(movimiento.getClaveIdempotencia()).isEqualTo(CLAVE);
        assertThat(abono.tipo()).isEqualTo(TipoMovimiento.ABONO);
        assertThat(abono.numeroCuenta()).isEqualTo("1234567897");
        assertThat(abono.monto()).isEqualByComparingTo("50.00");
        assertThat(abono.concepto()).isEqualTo("Depósito en ventanilla");
    }

    @Test
    void abonoMayorAlMaximoLanzaMontoInvalido() {
        assertThatThrownBy(() -> service.abonar(abono("50000.01", "Depósito"), EJECUTIVO))
                .isInstanceOf(MontoInvalidoException.class);
        verify(movimientoRepository, never()).saveAndFlush(any());
    }

    @Test
    void abonoACuentaNoActivaOClienteInactivoLanzaCuentaNoOperable() {
        Cuenta inactiva = cuentaBloqueada(EstatusCuenta.INACTIVA, true, "100.00");
        assertThatThrownBy(() -> service.abonar(abono("50.00", "Depósito"), EJECUTIVO))
                .isInstanceOf(CuentaNoOperableException.class);

        inactiva.setEstatus(EstatusCuenta.ACTIVA);
        inactiva.getCliente().setActivo(false);
        assertThatThrownBy(() -> service.abonar(abono("50.00", "Depósito"), EJECUTIVO))
                .isInstanceOf(CuentaNoOperableException.class);
        assertThat(inactiva.getSaldo()).isEqualByComparingTo("100.00");
        verify(movimientoRepository, never()).saveAndFlush(any());
    }

    @Test
    void abonoACuentaInexistenteLanzaNoEncontrada() {
        when(cuentaRepository.bloquearPorNumeroCuenta("1234567897")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.abonar(abono("50.00", "Depósito"), EJECUTIVO))
                .isInstanceOf(CuentaNoEncontradaException.class);
    }

    @Test
    void mismaClaveYMismosDatosDevuelveElAbonoOriginalSinSumarDeNuevo() {
        Cuenta cuenta = cuentaBloqueada(EstatusCuenta.ACTIVA, true, "150.00");
        MovimientoCuenta original = MovimientoCuenta.abono(cuenta, 7, new BigDecimal("50.00"), "Depósito", CLAVE);
        when(movimientoRepository.findByCuenta_IdAndClaveIdempotencia(10L, CLAVE)).thenReturn(Optional.of(original));

        MovimientoResponse repetido = service.abonar(abono("50.00", "Depósito"), EJECUTIVO);

        assertThat(repetido.saldoResultante()).isEqualByComparingTo("150.00");
        assertThat(cuenta.getSaldo()).isEqualByComparingTo("150.00");
        verify(movimientoRepository, never()).saveAndFlush(any());
    }

    @Test
    void mismaClaveConOtroMontoLanzaClaveReutilizada() {
        Cuenta cuenta = cuentaBloqueada(EstatusCuenta.ACTIVA, true, "150.00");
        MovimientoCuenta original = MovimientoCuenta.abono(cuenta, 7, new BigDecimal("50.00"), "Depósito", CLAVE);
        when(movimientoRepository.findByCuenta_IdAndClaveIdempotencia(10L, CLAVE)).thenReturn(Optional.of(original));

        assertThatThrownBy(() -> service.abonar(abono("60.00", "Depósito"), EJECUTIVO))
                .isInstanceOf(ClaveIdempotenciaReutilizadaException.class)
                .hasMessageContaining("abono");
        assertThat(cuenta.getSaldo()).isEqualByComparingTo("150.00");
    }

    @Test
    @SuppressWarnings("unchecked")
    void clienteSoloConsultaMovimientosDeSusCuentas() {
        when(movimientoRepository.findAll(any(Specification.class), any(Pageable.class))).thenReturn(Page.empty());

        service.consultarMovimientos(new ConsultaMovimientosRequest(null, null, null, null, null, null), CLIENTE);

        ArgumentCaptor<Specification<MovimientoCuenta>> criterios = ArgumentCaptor.forClass(Specification.class);
        ArgumentCaptor<Pageable> paginacion = ArgumentCaptor.forClass(Pageable.class);
        verify(movimientoRepository).findAll(criterios.capture(), paginacion.capture());
        Root<MovimientoCuenta> raiz = mock(Root.class);
        Path<Object> cuenta = mock(Path.class);
        Path<Object> cliente = mock(Path.class);
        Path<Object> id = mock(Path.class);
        when(raiz.get("cuenta")).thenReturn(cuenta);
        when(cuenta.get("cliente")).thenReturn(cliente);
        when(cliente.get("id")).thenReturn(id);
        CriteriaBuilder cb = mock(CriteriaBuilder.class);

        criterios.getValue().toPredicate(raiz, mock(CriteriaQuery.class), cb);

        verify(cb).equal(id, 1);
        assertThat(paginacion.getValue().getSort())
                .isEqualTo(Sort.by(Sort.Order.desc("fecha"), Sort.Order.desc("id")));
    }

    @Test
    void consultaDeMovimientosConFechasInvertidasLanzaValidacion() {
        ConsultaMovimientosRequest consulta = new ConsultaMovimientosRequest(null, null,
                LocalDate.of(2026, 12, 5), LocalDate.of(2026, 12, 4), null, null);

        assertThatThrownBy(() -> service.consultarMovimientos(consulta, CLIENTE))
                .isInstanceOf(ValidacionException.class);
    }

    private Cuenta cuentaBloqueada(EstatusCuenta estatus, boolean clienteActivo, String saldo) {
        Cliente cliente = DatosPrueba.cliente(1);
        cliente.setActivo(clienteActivo);
        Cuenta cuenta = DatosPrueba.cuenta(cliente, estatus, saldo);
        when(cuentaRepository.bloquearPorNumeroCuenta("1234567897")).thenReturn(Optional.of(cuenta));
        return cuenta;
    }

    private static AbonoRequest abono(String monto, String concepto) {
        return new AbonoRequest(CLAVE, "1234567897", new BigDecimal(monto), concepto);
    }
}
