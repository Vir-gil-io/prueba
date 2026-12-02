package com.proyecto.servicios.service.pagos;

import com.proyecto.servicios.config.GestoPagoProperties;
import com.proyecto.servicios.config.OnboardingProperties;
import com.proyecto.servicios.entity.onboarding.Cuenta;
import com.proyecto.servicios.entity.pagos.MovimientoCuenta;
import com.proyecto.servicios.entity.pagos.PagoServicio;
import com.proyecto.servicios.enums.EstatusCuenta;
import com.proyecto.servicios.enums.EstatusPago;
import com.proyecto.servicios.enums.TipoMovimiento;
import com.proyecto.servicios.repositorys.onboarding.CuentaRepository;
import com.proyecto.servicios.repositorys.pagos.MovimientoCuentaRepository;
import com.proyecto.servicios.repositorys.pagos.PagoServicioRepository;
import com.proyecto.servicios.service.exception.ClienteInactivoException;
import com.proyecto.servicios.service.exception.CuentaNoOperableException;
import com.proyecto.servicios.service.exception.LimiteExcedidoException;
import com.proyecto.servicios.service.exception.OperacionNoAutorizadaException;
import com.proyecto.servicios.service.exception.PagoDuplicadoException;
import com.proyecto.servicios.service.exception.SaldoInsuficienteException;
import com.proyecto.servicios.service.pagos.RegistroPagoServicio.RegistroCargo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Optional;

import static com.proyecto.servicios.service.pagos.DatosPago.CLAVE;
import static com.proyecto.servicios.service.pagos.DatosPago.NUMERO_CUENTA;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RegistroPagoServicioTest {

    private static final Integer CLIENTE = 1;

    @Mock
    private CuentaRepository cuentaRepository;
    @Mock
    private PagoServicioRepository pagoRepository;
    @Mock
    private MovimientoCuentaRepository movimientoRepository;
    @Mock
    private GeneradorUpc generadorUpc;

    private RegistroPagoServicio registro;
    private PagoCotizado cotizado;

    @BeforeEach
    void setUp() {
        registro = new RegistroPagoServicio(cuentaRepository, pagoRepository, movimientoRepository, generadorUpc,
                new GestoPagoProperties(), DatosPago.propiedades(),
                new OnboardingProperties(BigDecimal.ZERO, "America/Mexico_City"), DatosPago.RELOJ);
        cotizado = new PagoCotizado(DatosPago.productoServicio(), new BigDecimal("601.99"), new BigDecimal("10.00"),
                new BigDecimal("611.99"), "1111111111", "25720381", DatosPago.propiedades().ventanaDuplicadoServicio());
        lenient().when(generadorUpc.generar()).thenReturn("OBABCDEFGHIJKLM");
        lenient().when(pagoRepository.totalCargadoDesde(anyLong(), any(), any())).thenReturn(BigDecimal.ZERO);
    }

    @Test
    void descuentaElTotalRegistraElCargoYDejaElPagoPendiente() {
        Cuenta cuenta = DatosPago.cuenta(CLIENTE, "1000.00");
        when(cuentaRepository.bloquearPorNumeroCuenta(NUMERO_CUENTA)).thenReturn(Optional.of(cuenta));

        RegistroCargo resultado = registro.registrarCargo(DatosPago.solicitudServicio("601.99"), cotizado,
                DatosPago.usuario(CLIENTE));

        assertThat(resultado.nuevo()).isTrue();
        PagoServicio pago = resultado.pago();
        assertThat(cuenta.getSaldo()).isEqualByComparingTo("388.01");
        assertThat(pago.getEstatus()).isEqualTo(EstatusPago.PENDIENTE);
        assertThat(pago.getUpc()).isEqualTo("OBABCDEFGHIJKLM");
        // 18:00 UTC = 12:00 en Ciudad de México
        assertThat(pago.getHoraLocal()).isEqualTo("20260615120000");
        assertThat(pago.getUnidad()).isEqualTo("ONBOARDING");
        assertThat(pago.getFechaProximaVerificacion()).isEqualTo(DatosPago.ahora().plusMinutes(3));
        verify(pagoRepository).saveAndFlush(pago);
        ArgumentCaptor<MovimientoCuenta> movimiento = ArgumentCaptor.forClass(MovimientoCuenta.class);
        verify(movimientoRepository).save(movimiento.capture());
        assertThat(movimiento.getValue().getTipo()).isEqualTo(TipoMovimiento.CARGO);
        assertThat(movimiento.getValue().getMonto()).isEqualByComparingTo("611.99");
        assertThat(movimiento.getValue().getSaldoResultante()).isEqualByComparingTo("388.01");
    }

    @Test
    void laClaveYaRegistradaSeDetectaConLaCuentaBloqueadaYNoCobra() {
        Cuenta cuenta = DatosPago.cuenta(CLIENTE, "1000.00");
        PagoServicio previo = DatosPago.pagoPendiente(cuenta);
        when(cuentaRepository.bloquearPorNumeroCuenta(NUMERO_CUENTA)).thenReturn(Optional.of(cuenta));
        when(pagoRepository.findByClienteIdAndClaveIdempotencia(CLIENTE, CLAVE)).thenReturn(Optional.of(previo));

        RegistroCargo resultado = registro.registrarCargo(DatosPago.solicitudServicio("601.99"), cotizado,
                DatosPago.usuario(CLIENTE));

        assertThat(resultado.nuevo()).isFalse();
        assertThat(resultado.pago()).isSameAs(previo);
        assertThat(cuenta.getSaldo()).isEqualByComparingTo("1000.00");
        verify(pagoRepository, never()).saveAndFlush(any());
    }

    @Test
    void laCuentaDeOtroClienteNoSePuedeUsar() {
        when(cuentaRepository.bloquearPorNumeroCuenta(NUMERO_CUENTA)).thenReturn(Optional.of(DatosPago.cuenta(2, "1000.00")));

        assertThatThrownBy(() -> registro.registrarCargo(DatosPago.solicitudServicio("601.99"), cotizado,
                DatosPago.usuario(CLIENTE))).isInstanceOf(OperacionNoAutorizadaException.class);
    }

    @Test
    void cuentaNoActivaOClienteDadoDeBaja() {
        Cuenta bloqueada = DatosPago.cuenta(CLIENTE, "1000.00");
        bloqueada.setEstatus(EstatusCuenta.BLOQUEADA);
        when(cuentaRepository.bloquearPorNumeroCuenta(NUMERO_CUENTA)).thenReturn(Optional.of(bloqueada));
        assertThatThrownBy(() -> registro.registrarCargo(DatosPago.solicitudServicio("601.99"), cotizado,
                DatosPago.usuario(CLIENTE))).isInstanceOf(CuentaNoOperableException.class).hasMessageContaining("BLOQUEADA");

        Cuenta deBaja = DatosPago.cuenta(CLIENTE, "1000.00");
        deBaja.getCliente().darDeBaja(OffsetDateTime.now(DatosPago.RELOJ));
        when(cuentaRepository.bloquearPorNumeroCuenta(NUMERO_CUENTA)).thenReturn(Optional.of(deBaja));
        assertThatThrownBy(() -> registro.registrarCargo(DatosPago.solicitudServicio("601.99"), cotizado,
                DatosPago.usuario(CLIENTE))).isInstanceOf(ClienteInactivoException.class);
    }

    @Test
    void saldoInsuficienteNoCobraNada() {
        Cuenta cuenta = DatosPago.cuenta(CLIENTE, "611.98");
        when(cuentaRepository.bloquearPorNumeroCuenta(NUMERO_CUENTA)).thenReturn(Optional.of(cuenta));

        assertThatThrownBy(() -> registro.registrarCargo(DatosPago.solicitudServicio("601.99"), cotizado,
                DatosPago.usuario(CLIENTE))).isInstanceOf(SaldoInsuficienteException.class);
        assertThat(cuenta.getSaldo()).isEqualByComparingTo("611.98");
        verify(movimientoRepository, never()).save(any());
    }

    @Test
    void pagoIdenticoDentroDeLaVentanaEsDuplicado() {
        Cuenta cuenta = DatosPago.cuenta(CLIENTE, "1000.00");
        when(cuentaRepository.bloquearPorNumeroCuenta(NUMERO_CUENTA)).thenReturn(Optional.of(cuenta));
        when(pagoRepository.existeSimilar(eq(10L), eq(76), eq(205), eq("1111111111"), eq("25720381"),
                eq(new BigDecimal("601.99")), eq(EstatusPago.CON_CARGO_VIGENTE), eq(DatosPago.ahora().minusHours(24))))
                .thenReturn(true);

        assertThatThrownBy(() -> registro.registrarCargo(DatosPago.solicitudServicio("601.99"), cotizado,
                DatosPago.usuario(CLIENTE))).isInstanceOf(PagoDuplicadoException.class).hasMessageContaining("24 h");
    }

    @Test
    void limiteDiarioSeCuentaDesdeLaMedianocheDeCiudadDeMexico() {
        Cuenta cuenta = DatosPago.cuenta(CLIENTE, "50000.00");
        when(cuentaRepository.bloquearPorNumeroCuenta(NUMERO_CUENTA)).thenReturn(Optional.of(cuenta));
        OffsetDateTime medianocheCdmx = OffsetDateTime.parse("2026-06-15T06:00:00Z");
        when(pagoRepository.totalCargadoDesde(eq(10L), eq(EstatusPago.CON_CARGO_VIGENTE),
                eq(medianocheCdmx.atZoneSameInstant(java.time.ZoneId.of("America/Mexico_City")).toOffsetDateTime())))
                .thenReturn(new BigDecimal("19500.00"));

        assertThatThrownBy(() -> registro.registrarCargo(DatosPago.solicitudServicio("601.99"), cotizado,
                DatosPago.usuario(CLIENTE))).isInstanceOf(LimiteExcedidoException.class).hasMessageContaining("500.00");
        assertThat(cuenta.getSaldo()).isEqualByComparingTo("50000.00");
    }
}
