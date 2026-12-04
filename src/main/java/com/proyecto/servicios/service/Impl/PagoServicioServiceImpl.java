package com.proyecto.servicios.service.Impl;

import com.proyecto.servicios.client.GestoPagoTransaccionClient;
import com.proyecto.servicios.client.ResultadoTransaccionGestoPago;
import com.proyecto.servicios.config.OnboardingProperties;
import com.proyecto.servicios.entity.pagos.PagoServicio;
import com.proyecto.servicios.enums.EstatusPago;
import com.proyecto.servicios.enums.OperacionGestoPago;
import com.proyecto.servicios.mapper.PagoServicioMapper;
import com.proyecto.servicios.model.PaginaResponse;
import com.proyecto.servicios.model.pagos.ConsultaPagosRequest;
import com.proyecto.servicios.model.pagos.PagoServicioRequest;
import com.proyecto.servicios.model.pagos.PagoServicioResponse;
import com.proyecto.servicios.model.pagos.VerificacionPagoRequest;
import com.proyecto.servicios.repositorys.pagos.PagoServicioRepository;
import com.proyecto.servicios.security.UsuarioAutenticado;
import com.proyecto.servicios.service.ConciliacionPagoService;
import com.proyecto.servicios.service.PagoServicioService;
import com.proyecto.servicios.service.exception.ClaveIdempotenciaReutilizadaException;
import com.proyecto.servicios.service.exception.PagoNoEncontradoException;
import com.proyecto.servicios.service.exception.PagoNoProcesadoException;
import com.proyecto.servicios.service.exception.PagoRechazadoException;
import com.proyecto.servicios.service.exception.PagosNoDisponiblesException;
import com.proyecto.servicios.service.exception.ValidacionException;
import com.proyecto.servicios.service.pagos.PagoCotizado;
import com.proyecto.servicios.service.pagos.ProcesadorResultadoPago;
import com.proyecto.servicios.service.pagos.RegistroPagoServicio;
import com.proyecto.servicios.service.pagos.RegistroPagoServicio.RegistroCargo;
import com.proyecto.servicios.service.pagos.ValidadorPagoServicio;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Locale;
import java.util.Objects;

import static com.proyecto.servicios.repositorys.pagos.PagoSpecifications.creadoAntesDe;
import static com.proyecto.servicios.repositorys.pagos.PagoSpecifications.creadoDesde;
import static com.proyecto.servicios.repositorys.pagos.PagoSpecifications.deCuenta;
import static com.proyecto.servicios.repositorys.pagos.PagoSpecifications.delCliente;
import static com.proyecto.servicios.repositorys.pagos.PagoSpecifications.igual;

/**
 * Orquesta el flujo completo de un pago de servicio:
 *
 * <ol>
 *     <li><b>Idempotencia</b>: la misma clave del cliente devuelve el pago ya registrado, sin otro cargo.</li>
 *     <li><b>Disponibilidad</b>: sin token o llaves de cifrado se responde 503 antes de cobrar.</li>
 *     <li><b>Validación</b> contra el catálogo: producto, tipo de operación, monto y comisión.</li>
 *     <li><b>Cargo</b> (transacción corta con la cuenta bloqueada): titular, estatus, duplicados,
 *     límite diario y saldo; el pago queda PENDIENTE con el total ya descontado.</li>
 *     <li><b>Envío</b> a sendTx, fuera de la transacción y sin reintentos.</li>
 *     <li><b>Resultado</b>: APLICADO; RECHAZADO con reintegro; o EN_VERIFICACION si no hay certeza, para
 *     que la conciliación lo resuelva con confirmTx.</li>
 * </ol>
 */
@Slf4j
@Service
public class PagoServicioServiceImpl implements PagoServicioService {

    private static final String RESTRICCION_IDEMPOTENCIA = "uq_pagos_servicio_idempotencia";
    private static final String CODIGO_DUPLICADO = "06";
    private static final String CODIGO_SALDO_DISTRIBUIDOR = "02";

    private final PagoServicioRepository pagoRepository;
    private final ValidadorPagoServicio validador;
    private final RegistroPagoServicio registroPago;
    private final ProcesadorResultadoPago procesador;
    private final GestoPagoTransaccionClient transaccionClient;
    private final ConciliacionPagoService conciliacionPagoService;
    private final PagoServicioMapper pagoMapper;
    private final OnboardingProperties onboardingProperties;

    public PagoServicioServiceImpl(PagoServicioRepository pagoRepository,
                                   ValidadorPagoServicio validador,
                                   RegistroPagoServicio registroPago,
                                   ProcesadorResultadoPago procesador,
                                   GestoPagoTransaccionClient transaccionClient,
                                   ConciliacionPagoService conciliacionPagoService,
                                   PagoServicioMapper pagoMapper,
                                   OnboardingProperties onboardingProperties) {
        this.pagoRepository = pagoRepository;
        this.validador = validador;
        this.registroPago = registroPago;
        this.procesador = procesador;
        this.transaccionClient = transaccionClient;
        this.conciliacionPagoService = conciliacionPagoService;
        this.pagoMapper = pagoMapper;
        this.onboardingProperties = onboardingProperties;
    }

    @Override
    public ResultadoPago pagar(PagoServicioRequest solicitud, UsuarioAutenticado usuario) {
        var previo = pagoRepository.findByClienteIdAndClaveIdempotencia(usuario.clienteId(), solicitud.claveIdempotencia());
        if (previo.isPresent()) {
            return repetir(previo.get(), solicitud);
        }
        if (!transaccionClient.configurado()) {
            log.error("Pagos deshabilitados: falta el token de GestoPago o la llave/vector de cifrado");
            throw new PagosNoDisponiblesException(
                    "El servicio de pagos no está disponible por el momento; no se realizó ningún cargo");
        }

        PagoCotizado cotizado = validador.validar(solicitud);
        RegistroCargo registro = registrarCargo(solicitud, cotizado, usuario);
        if (!registro.nuevo()) {
            return repetir(registro.pago(), solicitud);
        }

        PagoServicio pago = registro.pago();
        log.info("Pago {} registrado: cliente={} total={} upc={}", pago.getId(), usuario.clienteId(),
                pago.getTotal(), pago.getUpc());
        PagoServicio resuelto;
        try {
            ResultadoTransaccionGestoPago resultado = transaccionClient.enviar(pagoMapper.toSolicitudGestoPago(pago));
            resuelto = procesador.procesar(pago.getId(), OperacionGestoPago.SEND_TX, resultado);
        } catch (RuntimeException e) {
            // El cargo ya está hecho: cualquier falla inesperada al enviar o al guardar la respuesta deja el
            // pago PENDIENTE (202) y la conciliación lo resuelve con confirmTx. Nunca se reintenta sendTx.
            log.error("Pago {}: falla al enviar o registrar sendTx ({}); queda para conciliación",
                    pago.getId(), e.getClass().getSimpleName());
            resuelto = pago;
        }
        exigirNoRechazado(resuelto);
        return new ResultadoPago(pagoMapper.toResponse(resuelto), mensaje(resuelto.getEstatus()), false);
    }

    @Override
    public PaginaResponse<PagoServicioResponse> consultar(ConsultaPagosRequest consulta, UsuarioAutenticado usuario) {
        if (consulta.fechaDesde() != null && consulta.fechaHasta() != null
                && consulta.fechaDesde().isAfter(consulta.fechaHasta())) {
            throw new ValidacionException("La fecha inicial no puede ser posterior a la fecha final");
        }
        Specification<PagoServicio> filtros = Specification.where(delCliente(usuario.clienteId()))
                .and(igual("id", consulta.id()))
                .and(deCuenta(consulta.numeroCuenta()))
                .and(igual("estatus", consulta.estatus()))
                .and(igual("claveIdempotencia", consulta.claveIdempotencia()))
                .and(creadoDesde(inicioDe(consulta.fechaDesde())))
                .and(creadoAntesDe(inicioDe(consulta.fechaHasta() == null ? null : consulta.fechaHasta().plusDays(1))));
        Sort orden = Sort.by(Sort.Order.desc("fechaCreacion"), Sort.Order.desc("id"));
        return PaginaResponse.de(pagoRepository.findAll(filtros, consulta.paginacion(orden)), pagoMapper::toResponse);
    }

    @Override
    public ResultadoPago verificar(VerificacionPagoRequest solicitud, UsuarioAutenticado usuario) {
        PagoServicio pago = buscarPropio(solicitud.id(), usuario);
        if (pago.sinResultado()) {
            conciliacionPagoService.conciliar(pago.getId());
            pago = buscarPropio(solicitud.id(), usuario);
        }
        String mensaje = pago.sinResultado()
                ? "El pago sigue en verificación; el proveedor permite confirmarlo a partir de "
                + pago.getFechaProximaVerificacion()
                : mensaje(pago.getEstatus());
        return new ResultadoPago(pagoMapper.toResponse(pago), mensaje, false);
    }

    private RegistroCargo registrarCargo(PagoServicioRequest solicitud, PagoCotizado cotizado, UsuarioAutenticado usuario) {
        try {
            return registroPago.registrarCargo(solicitud, cotizado, usuario);
        } catch (DataIntegrityViolationException e) {
            // Dos peticiones simultáneas con la misma clave: la base admite solo una; esta devuelve aquella.
            if (String.valueOf(e.getMostSpecificCause().getMessage()).toLowerCase(Locale.ROOT).contains(RESTRICCION_IDEMPOTENCIA)) {
                PagoServicio existente = pagoRepository
                        .findByClienteIdAndClaveIdempotencia(usuario.clienteId(), solicitud.claveIdempotencia())
                        .orElseThrow(() -> e);
                return new RegistroCargo(existente, false);
            }
            throw e;
        }
    }

    /** Misma clave: mismos datos → mismo resultado sin cobrar de nuevo; datos distintos → 409. */
    private ResultadoPago repetir(PagoServicio pago, PagoServicioRequest solicitud) {
        if (!mismosDatos(pago, solicitud)) {
            throw new ClaveIdempotenciaReutilizadaException();
        }
        log.info("Pago {}: petición repetida con la misma clave de idempotencia; no se hace otro cargo", pago.getId());
        exigirNoRechazado(pago);
        return new ResultadoPago(pagoMapper.toResponse(pago),
                "La solicitud ya se había recibido con esta clave de idempotencia; se devuelve el pago original "
                        + "sin hacer otro cargo. " + pagoMapper.describir(pago.getEstatus()), true);
    }

    private static boolean mismosDatos(PagoServicio pago, PagoServicioRequest solicitud) {
        return pago.getCuenta().getNumeroCuenta().equals(solicitud.numeroCuenta())
                && pago.getIdServicio().equals(solicitud.idServicio())
                && pago.getIdProducto().equals(solicitud.idProducto())
                && pago.getMonto().compareTo(solicitud.monto()) == 0
                && Objects.equals(pago.getReferencia(), solicitud.referencia())
                && (solicitud.telefono() == null || solicitud.telefono().equals(pago.getTelefono()));
    }

    /** Un pago rechazado ya tiene su reintegro: se informa con el error que corresponde a la causa. */
    private void exigirNoRechazado(PagoServicio pago) {
        if (pago.getEstatus() != EstatusPago.RECHAZADO) {
            return;
        }
        String folio = " (folio " + pago.getId() + ")";
        String codigo = pago.getCodigoRespuesta();
        if (codigo == null) {
            throw new PagoNoProcesadoException("No fue posible procesar el pago con el proveedor; no se realizó "
                    + "ningún cargo y el monto se reintegró a la cuenta" + folio + ". Intente más tarde");
        }
        if (CODIGO_DUPLICADO.equals(codigo)) {
            throw new PagoRechazadoException("El proveedor indica que este pago ya se había aplicado anteriormente; "
                    + "no se cobró de nuevo y el monto se reintegró a la cuenta" + folio);
        }
        if (CODIGO_SALDO_DISTRIBUIDOR.equals(codigo)) {
            throw new PagoRechazadoException("El servicio no está disponible por el momento; el monto se reintegró "
                    + "a la cuenta" + folio);
        }
        throw new PagoRechazadoException("El proveedor rechazó el pago; el monto se reintegró a la cuenta" + folio
                + ". Verifique la referencia, el teléfono y el monto");
    }

    private String mensaje(EstatusPago estatus) {
        return switch (estatus) {
            case APLICADO -> "Pago aplicado";
            case PENDIENTE, EN_VERIFICACION -> "No se recibió confirmación del proveedor; el pago está en verificación "
                    + "y el monto permanece retenido hasta conocer el resultado. Consulte su estatus en /pagos/consulta";
            case CONCILIACION_MANUAL -> "El pago está en aclaración con el proveedor; el monto permanece retenido";
            case RECHAZADO -> "El pago no se aplicó y el monto se reintegró a la cuenta";
        };
    }

    private PagoServicio buscarPropio(Long id, UsuarioAutenticado usuario) {
        return pagoRepository.findByIdAndClienteId(id, usuario.clienteId())
                .orElseThrow(() -> new PagoNoEncontradoException(id));
    }

    private OffsetDateTime inicioDe(LocalDate fecha) {
        return fecha == null ? null : fecha.atStartOfDay(onboardingProperties.zona()).toOffsetDateTime();
    }
}
