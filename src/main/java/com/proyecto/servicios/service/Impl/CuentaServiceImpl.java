package com.proyecto.servicios.service.Impl;

import com.proyecto.servicios.config.OnboardingProperties;
import com.proyecto.servicios.entity.onboarding.Cliente;
import com.proyecto.servicios.entity.onboarding.Cuenta;
import com.proyecto.servicios.enums.EstatusCuenta;
import com.proyecto.servicios.mapper.CuentaMapper;
import com.proyecto.servicios.model.PaginaResponse;
import com.proyecto.servicios.model.onboarding.ActualizacionCuentaRequest;
import com.proyecto.servicios.model.onboarding.CrearCuentaRequest;
import com.proyecto.servicios.model.onboarding.CuentaResponse;
import com.proyecto.servicios.model.onboarding.SaldoResponse;
import com.proyecto.servicios.repositorys.onboarding.ClienteRepository;
import com.proyecto.servicios.repositorys.onboarding.CuentaRepository;
import com.proyecto.servicios.service.CuentaService;
import com.proyecto.servicios.service.GeneradorNumeroCuenta;
import com.proyecto.servicios.service.exception.ClienteInactivoException;
import com.proyecto.servicios.service.exception.ClienteNoEncontradoException;
import com.proyecto.servicios.service.exception.CuentaNoEncontradaException;
import com.proyecto.servicios.service.exception.OperacionNoPermitidaException;
import com.proyecto.servicios.service.exception.ValidacionException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.EnumSet;
import java.util.List;

import static com.proyecto.servicios.repositorys.onboarding.OnboardingSpecifications.cuentaConEstatus;
import static com.proyecto.servicios.repositorys.onboarding.OnboardingSpecifications.cuentaDeCliente;

@Slf4j
@Service
public class CuentaServiceImpl implements CuentaService {

    private static final String SOLO_CLIENTES_ACTIVOS = "Solo los clientes activos pueden tener cuentas activas";

    private final CuentaRepository cuentaRepository;
    private final ClienteRepository clienteRepository;
    private final CuentaMapper cuentaMapper;
    private final GeneradorNumeroCuenta generadorNumeroCuenta;
    private final OnboardingProperties onboardingProperties;

    public CuentaServiceImpl(CuentaRepository cuentaRepository,
                             ClienteRepository clienteRepository,
                             CuentaMapper cuentaMapper,
                             GeneradorNumeroCuenta generadorNumeroCuenta,
                             OnboardingProperties onboardingProperties) {
        this.cuentaRepository = cuentaRepository;
        this.clienteRepository = clienteRepository;
        this.cuentaMapper = cuentaMapper;
        this.generadorNumeroCuenta = generadorNumeroCuenta;
        this.onboardingProperties = onboardingProperties;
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
    public CuentaResponse obtenerPorNumero(String numeroCuenta) {
        return cuentaMapper.toResponse(buscarCuenta(numeroCuenta));
    }

    @Override
    @Transactional(readOnly = true)
    public SaldoResponse consultarSaldo(String numeroCuenta) {
        return cuentaRepository.consultarSaldo(numeroCuenta)
                .orElseThrow(() -> new CuentaNoEncontradaException(numeroCuenta));
    }

    @Override
    @Transactional(readOnly = true)
    public PaginaResponse<CuentaResponse> buscar(Integer clienteId, EstatusCuenta estatus, int pagina, int tamanio) {
        if (clienteId != null && !clienteRepository.existsById(clienteId)) {
            throw new ClienteNoEncontradoException("id " + clienteId);
        }
        Specification<Cuenta> filtro = Specification.where(cuentaDeCliente(clienteId)).and(cuentaConEstatus(estatus));
        return PaginaResponse.de(
                cuentaRepository.findAll(filtro, PageRequest.of(pagina, tamanio, Sort.by("id"))),
                cuentaMapper::toResponse);
    }

    /**
     * Cambia el estatus de la cuenta respetando las reglas: una cuenta CANCELADA es definitiva,
     * solo se activa si su cliente está activo y solo se cancela con saldo cero.
     */
    @Override
    @Transactional
    public CuentaResponse actualizar(String numeroCuenta, ActualizacionCuentaRequest request) {
        Cuenta cuenta = buscarCuenta(numeroCuenta);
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

    private Cuenta buscarCuenta(String numeroCuenta) {
        return cuentaRepository.findByNumeroCuenta(numeroCuenta)
                .orElseThrow(() -> new CuentaNoEncontradaException(numeroCuenta));
    }
}
