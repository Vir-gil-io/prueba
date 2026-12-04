package com.proyecto.servicios.service.Impl;

import com.proyecto.servicios.config.OnboardingProperties;
import com.proyecto.servicios.entity.onboarding.Cliente;
import com.proyecto.servicios.mapper.ClienteMapper;
import com.proyecto.servicios.model.PaginaResponse;
import com.proyecto.servicios.model.onboarding.ActualizacionClienteRequest;
import com.proyecto.servicios.model.onboarding.ClienteResponse;
import com.proyecto.servicios.model.onboarding.ConsultaClientesRequest;
import com.proyecto.servicios.model.onboarding.CuentaResponse;
import com.proyecto.servicios.model.onboarding.RegistroClienteRequest;
import com.proyecto.servicios.model.onboarding.RegistroClienteResponse;
import com.proyecto.servicios.model.onboarding.UsuarioResponse;
import com.proyecto.servicios.repositorys.onboarding.ClienteRepository;
import com.proyecto.servicios.security.UsuarioAutenticado;
import com.proyecto.servicios.service.ClienteService;
import com.proyecto.servicios.service.CuentaService;
import com.proyecto.servicios.service.UsuarioService;
import com.proyecto.servicios.service.exception.ClienteInactivoException;
import com.proyecto.servicios.service.exception.ClienteNoEncontradoException;
import com.proyecto.servicios.service.exception.ClienteYaRegistradoException;
import com.proyecto.servicios.service.exception.CorreoDuplicadoException;
import com.proyecto.servicios.service.exception.CurpDuplicadaException;
import com.proyecto.servicios.service.exception.OperacionNoAutorizadaException;
import com.proyecto.servicios.service.exception.RfcDuplicadoException;
import com.proyecto.servicios.service.exception.ValidacionException;
import com.proyecto.servicios.tools.NormalizadorTexto;
import com.proyecto.servicios.validacion.CoherenciaIdentidad;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.Optional;

import static com.proyecto.servicios.repositorys.onboarding.OnboardingSpecifications.clienteConCuenta;
import static com.proyecto.servicios.repositorys.onboarding.OnboardingSpecifications.clienteConEstado;
import static com.proyecto.servicios.repositorys.onboarding.OnboardingSpecifications.igual;
import static com.proyecto.servicios.repositorys.onboarding.OnboardingSpecifications.registradoAntesDe;
import static com.proyecto.servicios.repositorys.onboarding.OnboardingSpecifications.registradoDesde;

@Slf4j
@Service
public class ClienteServiceImpl implements ClienteService {

    private final ClienteRepository clienteRepository;
    private final ClienteMapper clienteMapper;
    private final CuentaService cuentaService;
    private final UsuarioService usuarioService;
    private final OnboardingProperties onboardingProperties;
    private final Clock clock;

    public ClienteServiceImpl(ClienteRepository clienteRepository,
                              ClienteMapper clienteMapper,
                              CuentaService cuentaService,
                              UsuarioService usuarioService,
                              OnboardingProperties onboardingProperties,
                              Clock clock) {
        this.clienteRepository = clienteRepository;
        this.clienteMapper = clienteMapper;
        this.cuentaService = cuentaService;
        this.usuarioService = usuarioService;
        this.onboardingProperties = onboardingProperties;
        this.clock = clock;
    }

    /**
     * Alta completa en una sola transacción: si falla la cuenta o el usuario no queda ningún
     * registro a medias. La contraseña se valida antes de escribir en la base.
     */
    @Override
    @Transactional
    public RegistroClienteResponse registrar(RegistroClienteRequest request) {
        usuarioService.validarContrasena(request.password());
        Cliente cliente = clienteMapper.toEntity(request);
        validarUnicidad(cliente);

        clienteRepository.save(cliente);
        CuentaResponse cuenta = cuentaService.abrirCuenta(cliente, onboardingProperties.saldoInicial());
        UsuarioResponse usuario = usuarioService.crearParaCliente(cliente, request.password());

        log.info("Cliente registrado id={} con cuenta id={} y usuario id={}", cliente.getId(), cuenta.id(), usuario.id());
        return new RegistroClienteResponse(clienteMapper.toResponse(cliente), cuenta, usuario);
    }

    /**
     * Consulta única con criterios combinables. Las claves (CURP, RFC, correo) y los nombres se
     * normalizan igual que al guardar, así que no importan acentos ni mayúsculas; el rango de fechas es
     * inclusivo en días completos de la zona configurada.
     */
    @Override
    @Transactional(readOnly = true)
    public PaginaResponse<ClienteResponse> consultar(ConsultaClientesRequest consulta, UsuarioAutenticado solicitante) {
        LocalDate fechaDesde = consulta.fechaDesde();
        LocalDate fechaHasta = consulta.fechaHasta();
        if (fechaDesde != null && fechaHasta != null && fechaDesde.isAfter(fechaHasta)) {
            throw new ValidacionException("La fecha inicial no puede ser posterior a la fecha final");
        }
        ZoneId zona = onboardingProperties.zona();
        OffsetDateTime desde = fechaDesde == null ? null : fechaDesde.atStartOfDay(zona).toOffsetDateTime();
        OffsetDateTime hasta = fechaHasta == null ? null : fechaHasta.plusDays(1).atStartOfDay(zona).toOffsetDateTime();

        Specification<Cliente> criterios = Specification
                .<Cliente>where(igual("id", consulta.id()))
                .and(igual("curp", NormalizadorTexto.clave(consulta.curp())))
                .and(igual("rfc", NormalizadorTexto.clave(consulta.rfc())))
                .and(igual("correo", NormalizadorTexto.correo(consulta.correo())))
                .and(clienteConCuenta(consulta.numeroCuenta()))
                .and(igual("nombre", NormalizadorTexto.nombre(consulta.nombre())))
                .and(igual("apellidoPaterno", NormalizadorTexto.nombre(consulta.apellidoPaterno())))
                .and(igual("apellidoMaterno", NormalizadorTexto.nombre(consulta.apellidoMaterno())))
                .and(clienteConEstado(consulta.activo()))
                .and(registradoDesde(desde))
                .and(registradoAntesDe(hasta))
                .and(igual("id", solicitante.clienteVisible()));

        return PaginaResponse.de(
                clienteRepository.findAll(criterios, consulta.paginacion(Sort.by("id"))),
                clienteMapper::toResponse);
    }

    @Override
    @Transactional
    public ClienteResponse actualizar(ActualizacionClienteRequest request, UsuarioAutenticado solicitante) {
        if (request.estaVacia()) {
            throw new ValidacionException("Debe enviar al menos un campo a modificar además del id");
        }
        if (!solicitante.esEjecutivo()) {
            if (!request.id().equals(solicitante.clienteId())) {
                throw new OperacionNoAutorizadaException("Solo puede modificar sus propios datos");
            }
            if (request.activo() != null) {
                throw new OperacionNoAutorizadaException("Solo un ejecutivo puede dar de baja o reactivar a un cliente");
            }
        }
        Cliente cliente = clienteRepository.findById(request.id())
                .orElseThrow(() -> new ClienteNoEncontradoException("id " + request.id()));
        validarCoherenciaConCurp(cliente.getCurp(), request.datosPersonales());
        boolean darDeBaja = Boolean.FALSE.equals(request.activo()) && cliente.isActivo();
        boolean reactivar = Boolean.TRUE.equals(request.activo()) && !cliente.isActivo();
        boolean modificaDatos = request.datosPersonales() != null || request.contacto() != null
                || request.domicilio() != null || request.informacionLaboral() != null;

        if (!cliente.isActivo() && !reactivar && modificaDatos) {
            throw new ClienteInactivoException("El cliente está dado de baja; reactívelo antes de modificar sus datos");
        }
        validarCambioDeCorreo(cliente, request);

        clienteMapper.aplicarCambios(request, cliente);
        if (darDeBaja) {
            cliente.darDeBaja(OffsetDateTime.now(clock));
            cuentaService.inactivarCuentasDeCliente(cliente.getId());
            log.info("Baja lógica del cliente id={}", cliente.getId());
        } else if (reactivar) {
            cliente.reactivar();
            log.info("Cliente id={} reactivado", cliente.getId());
        }
        usuarioService.sincronizarConCliente(cliente);

        // El flush asigna fecha de actualización y versión antes de construir la respuesta.
        clienteRepository.saveAndFlush(cliente);
        return clienteMapper.toResponse(cliente);
    }

    /**
     * La CURP no se puede modificar, así que una fecha de nacimiento o un sexo nuevos deben coincidir con la
     * guardada. Una CURP guardada sin el formato oficial (datos anteriores a la validación) no se compara.
     */
    private static void validarCoherenciaConCurp(String curp, ActualizacionClienteRequest.DatosPersonales datos) {
        if (datos == null || !CoherenciaIdentidad.curpConFormato(curp)) {
            return;
        }
        if (datos.fechaNacimiento() != null && !CoherenciaIdentidad.curpCoincideConFecha(curp, datos.fechaNacimiento())) {
            throw new ValidacionException("La fecha de nacimiento no coincide con la CURP registrada");
        }
        if (datos.sexo() != null && !CoherenciaIdentidad.curpCoincideConSexo(curp, datos.sexo())) {
            throw new ValidacionException("El sexo no coincide con la CURP registrada");
        }
    }

    /** Distingue la misma persona (CURP y RFC del mismo cliente) de datos repetidos sueltos. */
    private void validarUnicidad(Cliente cliente) {
        Optional<Integer> clientePorCurp = clienteRepository.buscarIdPorCurp(cliente.getCurp());
        Optional<Integer> clientePorRfc = clienteRepository.buscarIdPorRfc(cliente.getRfc());
        if (clientePorCurp.isPresent() && clientePorCurp.equals(clientePorRfc)) {
            throw new ClienteYaRegistradoException();
        }
        if (clientePorCurp.isPresent()) {
            throw new CurpDuplicadaException();
        }
        if (clientePorRfc.isPresent()) {
            throw new RfcDuplicadoException();
        }
        if (clienteRepository.existsByCorreo(cliente.getCorreo()) || usuarioService.correoEnUso(cliente.getCorreo(), null)) {
            throw new CorreoDuplicadoException();
        }
    }

    private void validarCambioDeCorreo(Cliente cliente, ActualizacionClienteRequest request) {
        if (request.contacto() == null || request.contacto().correo() == null) {
            return;
        }
        String nuevoCorreo = NormalizadorTexto.correo(request.contacto().correo());
        if (nuevoCorreo.equals(cliente.getCorreo())) {
            return;
        }
        if (clienteRepository.existsByCorreoAndIdNot(nuevoCorreo, cliente.getId())
                || usuarioService.correoEnUso(nuevoCorreo, cliente.getId())) {
            throw new CorreoDuplicadoException();
        }
    }
}
