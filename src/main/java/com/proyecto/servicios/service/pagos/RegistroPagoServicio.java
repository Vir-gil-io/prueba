package com.proyecto.servicios.service.pagos;

import com.proyecto.servicios.config.GestoPagoProperties;
import com.proyecto.servicios.config.OnboardingProperties;
import com.proyecto.servicios.config.PagosProperties;
import com.proyecto.servicios.entity.onboarding.Cuenta;
import com.proyecto.servicios.entity.pagos.MovimientoCuenta;
import com.proyecto.servicios.entity.pagos.PagoServicio;
import com.proyecto.servicios.enums.EstatusCuenta;
import com.proyecto.servicios.enums.EstatusPago;
import com.proyecto.servicios.enums.TipoMovimiento;
import com.proyecto.servicios.model.pagos.PagoServicioRequest;
import com.proyecto.servicios.repositorys.onboarding.CuentaRepository;
import com.proyecto.servicios.repositorys.pagos.MovimientoCuentaRepository;
import com.proyecto.servicios.repositorys.pagos.PagoServicioRepository;
import com.proyecto.servicios.security.UsuarioAutenticado;
import com.proyecto.servicios.service.exception.ClienteInactivoException;
import com.proyecto.servicios.service.exception.CuentaNoEncontradaException;
import com.proyecto.servicios.service.exception.CuentaNoOperableException;
import com.proyecto.servicios.service.exception.LimiteExcedidoException;
import com.proyecto.servicios.service.exception.OperacionNoAutorizadaException;
import com.proyecto.servicios.service.exception.PagoDuplicadoException;
import com.proyecto.servicios.service.exception.SaldoInsuficienteException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Optional;

/**
 * Primera fase del pago, en una transacción corta: bloquea la cuenta, valida identidad, estatus,
 * duplicados, límite diario y saldo, descuenta el total y registra el pago como PENDIENTE.
 *
 * <p>Estrategia: <b>se descuenta antes de llamar al proveedor</b>. Así el dinero nunca se entrega
 * sin haberse cobrado y dos pagos simultáneos no pueden gastar el mismo saldo (el {@code SELECT ...
 * FOR UPDATE} los serializa). La llamada a GestoPago ocurre después del commit, fuera de la
 * transacción: no se mantiene un bloqueo ni una conexión de base mientras se espera al proveedor.</p>
 */
@Component
public class RegistroPagoServicio {

    private static final DateTimeFormatter HORA_LOCAL = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private final CuentaRepository cuentaRepository;
    private final PagoServicioRepository pagoRepository;
    private final MovimientoCuentaRepository movimientoRepository;
    private final GeneradorUpc generadorUpc;
    private final GestoPagoProperties gestoPagoProperties;
    private final PagosProperties pagosProperties;
    private final OnboardingProperties onboardingProperties;
    private final Clock clock;

    public RegistroPagoServicio(CuentaRepository cuentaRepository,
                                PagoServicioRepository pagoRepository,
                                MovimientoCuentaRepository movimientoRepository,
                                GeneradorUpc generadorUpc,
                                GestoPagoProperties gestoPagoProperties,
                                PagosProperties pagosProperties,
                                OnboardingProperties onboardingProperties,
                                Clock clock) {
        this.cuentaRepository = cuentaRepository;
        this.pagoRepository = pagoRepository;
        this.movimientoRepository = movimientoRepository;
        this.generadorUpc = generadorUpc;
        this.gestoPagoProperties = gestoPagoProperties;
        this.pagosProperties = pagosProperties;
        this.onboardingProperties = onboardingProperties;
        this.clock = clock;
    }

    /**
     * Carga el total a la cuenta y crea el pago PENDIENTE. Si otra petición con la misma clave de
     * idempotencia ya se registró (se revisa con la cuenta bloqueada), devuelve ese pago sin cobrar.
     */
    @Transactional
    public RegistroCargo registrarCargo(PagoServicioRequest solicitud, PagoCotizado cotizado, UsuarioAutenticado usuario) {
        Cuenta cuenta = cuentaRepository.bloquearPorNumeroCuenta(solicitud.numeroCuenta())
                .orElseThrow(() -> new CuentaNoEncontradaException(solicitud.numeroCuenta()));
        validarTitularYEstatus(cuenta, usuario);

        Optional<PagoServicio> previo = pagoRepository.findByClienteIdAndClaveIdempotencia(
                usuario.clienteId(), solicitud.claveIdempotencia());
        if (previo.isPresent()) {
            return new RegistroCargo(previo.get(), false);
        }

        OffsetDateTime ahora = OffsetDateTime.now(clock);
        validarDuplicado(cuenta, solicitud, cotizado, ahora);
        validarLimiteDiario(cuenta, cotizado.total(), ahora);
        if (cuenta.getSaldo().compareTo(cotizado.total()) < 0) {
            throw new SaldoInsuficienteException();
        }

        PagoServicio pago = nuevoPago(cuenta, solicitud, cotizado, usuario, ahora);
        cuenta.setSaldo(cuenta.getSaldo().subtract(cotizado.total()));
        // saveAndFlush: un choque de idempotencia o de UPC aparece aquí y revierte también el cargo.
        pagoRepository.saveAndFlush(pago);
        movimientoRepository.save(new MovimientoCuenta(cuenta, pago, TipoMovimiento.CARGO, cotizado.total()));
        return new RegistroCargo(pago, true);
    }

    private void validarTitularYEstatus(Cuenta cuenta, UsuarioAutenticado usuario) {
        if (!cuenta.getCliente().getId().equals(usuario.clienteId())) {
            throw new OperacionNoAutorizadaException("La cuenta indicada no pertenece al cliente autenticado");
        }
        if (!cuenta.getCliente().isActivo()) {
            throw new ClienteInactivoException("El cliente está dado de baja y no puede realizar pagos");
        }
        if (cuenta.getEstatus() != EstatusCuenta.ACTIVA) {
            throw new CuentaNoOperableException("La cuenta está " + cuenta.getEstatus()
                    + "; solo las cuentas ACTIVAS pueden realizar pagos");
        }
    }

    /** Mismo destino y monto con cargo vigente dentro de la ventana del proveedor: doble clic o reintento. */
    private void validarDuplicado(Cuenta cuenta, PagoServicioRequest solicitud, PagoCotizado cotizado, OffsetDateTime ahora) {
        Duration ventana = cotizado.ventanaDuplicado();
        boolean duplicado = pagoRepository.existeSimilar(cuenta.getId(), solicitud.idServicio(), solicitud.idProducto(),
                cotizado.telefonoEnvio(), cotizado.referencia() == null ? "" : cotizado.referencia(),
                cotizado.monto(), EstatusPago.CON_CARGO_VIGENTE, ahora.minus(ventana));
        if (duplicado) {
            throw new PagoDuplicadoException("Ya existe un pago igual (mismo producto, destino y monto) en las últimas "
                    + describir(ventana) + "; consulte sus pagos antes de repetirlo");
        }
    }

    private void validarLimiteDiario(Cuenta cuenta, BigDecimal total, OffsetDateTime ahora) {
        ZonedDateTime inicioDelDia = LocalDate.now(clock.withZone(onboardingProperties.zona()))
                .atStartOfDay(onboardingProperties.zona());
        BigDecimal acumulado = pagoRepository.totalCargadoDesde(cuenta.getId(), EstatusPago.CON_CARGO_VIGENTE,
                inicioDelDia.toOffsetDateTime());
        if (acumulado.add(total).compareTo(pagosProperties.limiteDiario()) > 0) {
            throw new LimiteExcedidoException("El pago supera el límite diario de la cuenta ("
                    + pagosProperties.limiteDiario() + "); disponible hoy: "
                    + pagosProperties.limiteDiario().subtract(acumulado).max(BigDecimal.ZERO));
        }
    }

    private PagoServicio nuevoPago(Cuenta cuenta, PagoServicioRequest solicitud, PagoCotizado cotizado,
                                   UsuarioAutenticado usuario, OffsetDateTime ahora) {
        PagoServicio pago = new PagoServicio();
        pago.setCuenta(cuenta);
        pago.setClienteId(usuario.clienteId());
        pago.setClaveIdempotencia(solicitud.claveIdempotencia());
        pago.setIdServicio(solicitud.idServicio());
        pago.setIdProducto(solicitud.idProducto());
        pago.setServicio(recortar(cotizado.producto().getServicio()));
        pago.setProducto(recortar(cotizado.producto().getNombreProducto()));
        pago.setMonto(cotizado.monto());
        pago.setComision(cotizado.comision());
        pago.setTotal(cotizado.total());
        pago.setTelefono(cotizado.telefonoEnvio());
        pago.setReferencia(cotizado.referencia());
        pago.setUpc(generadorUpc.generar());
        pago.setHoraLocal(ahora.atZoneSameInstant(onboardingProperties.zona()).format(HORA_LOCAL));
        pago.setUnidad(gestoPagoProperties.getTransaccion().getUnidad());
        pago.setEstatus(EstatusPago.PENDIENTE);
        pago.setFechaEnvio(ahora);
        // Si la aplicación se detuviera a mitad del envío, la conciliación retoma el pago después de este plazo.
        pago.setFechaProximaVerificacion(ahora.plus(pagosProperties.esperaPendiente()));
        return pago;
    }

    private static String recortar(String texto) {
        String valor = texto == null || texto.isBlank() ? "SIN NOMBRE" : texto.strip();
        return valor.length() > 150 ? valor.substring(0, 150) : valor;
    }

    private static String describir(Duration ventana) {
        return ventana.toHours() >= 1 && ventana.toMinutesPart() == 0
                ? ventana.toHours() + " h" : ventana.toMinutes() + " min";
    }

    /** Pago registrado y si es nuevo ({@code false}: ya existía con la misma clave de idempotencia). */
    public record RegistroCargo(PagoServicio pago, boolean nuevo) {
    }
}
