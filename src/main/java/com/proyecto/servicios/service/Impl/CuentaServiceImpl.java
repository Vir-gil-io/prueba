package com.proyecto.servicios.service.Impl;

import com.proyecto.servicios.config.AbonosProperties;
import com.proyecto.servicios.config.OnboardingProperties;
import com.proyecto.servicios.entity.onboarding.Cliente;
import com.proyecto.servicios.entity.onboarding.Cuenta;
import com.proyecto.servicios.entity.pagos.MovimientoCuenta;
import com.proyecto.servicios.enums.EstatusCuenta;
import com.proyecto.servicios.mapper.CuentaMapper;
import com.proyecto.servicios.model.PaginaResponse;
import com.proyecto.servicios.model.onboarding.AbonoRequest;
import com.proyecto.servicios.model.onboarding.ActualizacionCuentaRequest;
import com.proyecto.servicios.model.onboarding.ConsultaCuentasRequest;
import com.proyecto.servicios.model.onboarding.ConsultaMovimientosRequest;
import com.proyecto.servicios.model.onboarding.CrearCuentaRequest;
import com.proyecto.servicios.model.onboarding.CuentaResponse;
import com.proyecto.servicios.model.onboarding.MovimientoResponse;
import com.proyecto.servicios.repositorys.onboarding.ClienteRepository;
import com.proyecto.servicios.repositorys.onboarding.CuentaRepository;
import com.proyecto.servicios.repositorys.pagos.MovimientoCuentaRepository;
import com.proyecto.servicios.repositorys.pagos.MovimientoSpecifications;
import com.proyecto.servicios.security.UsuarioAutenticado;
import com.proyecto.servicios.service.CuentaService;
import com.proyecto.servicios.service.GeneradorNumeroCuenta;
import com.proyecto.servicios.service.exception.ClaveIdempotenciaReutilizadaException;
import com.proyecto.servicios.service.exception.ClienteInactivoException;
import com.proyecto.servicios.service.exception.ClienteNoEncontradoException;
import com.proyecto.servicios.service.exception.CuentaNoEncontradaException;
import com.proyecto.servicios.service.exception.CuentaNoOperableException;
import com.proyecto.servicios.service.exception.MontoInvalidoException;
import com.proyecto.servicios.service.exception.OperacionNoPermitidaException;
import com.proyecto.servicios.service.exception.ValidacionException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;

import static com.proyecto.servicios.repositorys.onboarding.OnboardingSpecifications.cuentaConEstatus;
import static com.proyecto.servicios.repositorys.onboarding.OnboardingSpecifications.cuentaDeCliente;
import static com.proyecto.servicios.repositorys.onboarding.OnboardingSpecifications.igual;

@Slf4j
@Service
public class CuentaServiceImpl implements CuentaService {

    private static final String SOLO_CLIENTES_ACTIVOS = "Solo los clientes activos pueden tener cuentas activas";
    private static final String CLAVE_DE_OTRO_ABONO = "La clave de idempotencia ya se usó para un abono con datos "
            + "distintos; genere una clave nueva para cada abono";

    private final CuentaRepository cuentaRepository;
    private final ClienteRepository clienteRepository;
    private final MovimientoCuentaRepository movimientoRepository;
    private final CuentaMapper cuentaMapper;
    private final GeneradorNumeroCuenta generadorNumeroCuenta;
    private final OnboardingProperties onboardingProperties;
    private final AbonosProperties abonosProperties;

    public CuentaServiceImpl(CuentaRepository cuentaRepository,
                             ClienteRepository clienteRepository,
                             MovimientoCuentaRepository movimientoRepository,
                             CuentaMapper cuentaMapper,
                             GeneradorNumeroCuenta generadorNumeroCuenta,
                             OnboardingProperties onboardingProperties,
                             AbonosProperties abonosProperties) {
        this.cuentaRepository = cuentaRepository;
        this.clienteRepository = clienteRepository;
        this.movimientoRepository = movimientoRepository;
        this.cuentaMapper = cuentaMapper;
        this.generadorNumeroCuenta = generadorNumeroCuenta;
        this.onboardingProperties = onboardingProperties;
        this.abonosProperties = abonosProperties;
    }

    @Override
    @Transactional
    public CuentaResponse abrirCuenta(Cliente cliente, BigDecimal saldoInicial) {
        if (!cliente.isActivo()) {
            throw new ClienteInactivoException(SOLO_CLIENTES_ACTIVOS);
        }
        BigDecimal saldo = saldoInicial == null ? onboardingProperties.saldoInicial() : saldoInicial;
        if (saldo.signum() < 0) {
            throw new ValidacionException("El saldo inicial no puede ser negativo");
        }

        Cuenta cuenta = new Cuenta();
        cuenta.setCliente(cliente);
        cuenta.setNumeroCuenta(generadorNumeroCuenta.generarUnico());
        cuenta.setSaldo(saldo.setScale(2, RoundingMode.UNNECESSARY));
        cuenta.setEstatus(EstatusCuenta.ACTIVA);
        cuentaRepository.save(cuenta);

        log.info("Cuenta abierta id={} clienteId={}", cuenta.getId(), cliente.getId());
        return cuentaMapper.toResponse(cuenta);
    }

    @Override
    @Transactional
    public CuentaResponse crear(CrearCuentaRequest request) {
        Cliente cliente = clienteRepository.findById(request.clienteId())
                .orElseThrow(() -> new ClienteNoEncontradoException("id " + request.clienteId()));
        return abrirCuenta(cliente, request.saldoInicial());
    }

    @Override
    @Transactional(readOnly = true)
    public PaginaResponse<CuentaResponse> consultar(ConsultaCuentasRequest consulta, UsuarioAutenticado solicitante) {
        Specification<Cuenta> criterios = Specification
                .<Cuenta>where(igual("numeroCuenta", consulta.numeroCuenta()))
                .and(cuentaDeCliente(consulta.clienteId()))
                .and(cuentaConEstatus(consulta.estatus()))
                .and(cuentaDeCliente(solicitante.clienteVisible()));
        return PaginaResponse.de(
                cuentaRepository.findAll(criterios, consulta.paginacion(Sort.by("id"))),
                cuentaMapper::toResponse);
    }

    /**
     * Cambia el estatus de la cuenta respetando las reglas: una cuenta CANCELADA es definitiva,
     * solo se activa si su cliente está activo y solo se cancela con saldo cero.
     */
    @Override
    @Transactional
    public CuentaResponse actualizar(ActualizacionCuentaRequest request) {
        Cuenta cuenta = cuentaRepository.findByNumeroCuenta(request.numeroCuenta())
                .orElseThrow(() -> new CuentaNoEncontradaException(request.numeroCuenta()));
        EstatusCuenta actual = cuenta.getEstatus();
        EstatusCuenta nuevo = request.estatus();
        if (actual == nuevo) {
            return cuentaMapper.toResponse(cuenta);
        }
        if (actual == EstatusCuenta.CANCELADA) {
            throw new OperacionNoPermitidaException("Una cuenta cancelada no puede cambiar de estatus");
        }
        if (nuevo == EstatusCuenta.ACTIVA && !cuenta.getCliente().isActivo()) {
            throw new ClienteInactivoException(SOLO_CLIENTES_ACTIVOS);
        }
        if (nuevo == EstatusCuenta.CANCELADA && cuenta.getSaldo().signum() != 0) {
            throw new OperacionNoPermitidaException("Para cancelar la cuenta su saldo debe ser cero");
        }

        cuenta.setEstatus(nuevo);
        cuentaRepository.saveAndFlush(cuenta);
        log.info("Cuenta id={} cambió de {} a {}", cuenta.getId(), actual, nuevo);
        return cuentaMapper.toResponse(cuenta);
    }

    @Override
    @Transactional
    public void inactivarCuentasDeCliente(Integer clienteId) {
        List<Cuenta> activas = cuentaRepository.findByCliente_IdAndEstatusIn(clienteId, EnumSet.of(EstatusCuenta.ACTIVA));
        activas.forEach(cuenta -> cuenta.setEstatus(EstatusCuenta.INACTIVA));
        log.info("Cuentas inactivadas por baja del cliente id={}: {}", clienteId, activas.size());
    }

    /**
     * Con la cuenta bloqueada (FOR UPDATE) revisa primero la clave de idempotencia: un reintento devuelve
     * el abono original aunque la cuenta ya no esté activa. La llave única (cuenta_id, clave) respalda
     * la regla en la base.
     */
    @Override
    @Transactional
    public MovimientoResponse abonar(AbonoRequest request, UsuarioAutenticado ejecutivo) {
        BigDecimal monto = request.monto();
        if (monto.compareTo(abonosProperties.montoMaximo()) > 0) {
            throw new MontoInvalidoException("El abono no puede ser mayor a $" + abonosProperties.montoMaximo());
        }
        Cuenta cuenta = cuentaRepository.bloquearPorNumeroCuenta(request.numeroCuenta())
                .orElseThrow(() -> new CuentaNoEncontradaException(request.numeroCuenta()));
        String concepto = request.concepto().strip();
        Optional<MovimientoCuenta> previo = movimientoRepository.findByCuenta_IdAndClaveIdempotencia(
                cuenta.getId(), request.claveIdempotencia());
        if (previo.isPresent()) {
            MovimientoCuenta original = previo.get();
            if (original.getMonto().compareTo(monto) != 0 || !original.getConcepto().equals(concepto)) {
                throw new ClaveIdempotenciaReutilizadaException(CLAVE_DE_OTRO_ABONO);
            }
            log.info("Abono id={}: petición repetida con la misma clave; no se suma de nuevo", original.getId());
            return cuentaMapper.toResponse(original);
        }
        if (cuenta.getEstatus() != EstatusCuenta.ACTIVA || !cuenta.getCliente().isActivo()) {
            throw new CuentaNoOperableException("Solo se puede abonar a cuentas activas de clientes activos");
        }
        cuenta.setSaldo(cuenta.getSaldo().add(monto));
        MovimientoCuenta abono = movimientoRepository.saveAndFlush(
                MovimientoCuenta.abono(cuenta, ejecutivo.usuarioId(), monto, concepto, request.claveIdempotencia()));
        log.info("Ejecutivo id={} abonó a la cuenta id={} (movimiento id={})",
                ejecutivo.usuarioId(), cuenta.getId(), abono.getId());
        return cuentaMapper.toResponse(abono);
    }

    @Override
    @Transactional(readOnly = true)
    public PaginaResponse<MovimientoResponse> consultarMovimientos(ConsultaMovimientosRequest consulta,
                                                                   UsuarioAutenticado solicitante) {
        LocalDate fechaDesde = consulta.fechaDesde();
        LocalDate fechaHasta = consulta.fechaHasta();
        if (fechaDesde != null && fechaHasta != null && fechaDesde.isAfter(fechaHasta)) {
            throw new ValidacionException("La fecha inicial no puede ser posterior a la fecha final");
        }
        ZoneId zona = onboardingProperties.zona();
        Specification<MovimientoCuenta> criterios = Specification
                .where(MovimientoSpecifications.deCliente(solicitante.clienteVisible()))
                .and(MovimientoSpecifications.deCuenta(consulta.numeroCuenta()))
                .and(MovimientoSpecifications.deTipo(consulta.tipo()))
                .and(MovimientoSpecifications.desde(
                        fechaDesde == null ? null : fechaDesde.atStartOfDay(zona).toOffsetDateTime()))
                .and(MovimientoSpecifications.antesDe(
                        fechaHasta == null ? null : fechaHasta.plusDays(1).atStartOfDay(zona).toOffsetDateTime()));
        Sort orden = Sort.by(Sort.Order.desc("fecha"), Sort.Order.desc("id"));
        return PaginaResponse.de(movimientoRepository.findAll(criterios, consulta.paginacion(orden)),
                cuentaMapper::toResponse);
    }
}
