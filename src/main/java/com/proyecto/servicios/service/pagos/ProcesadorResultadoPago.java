package com.proyecto.servicios.service.pagos;

import com.proyecto.servicios.client.ResultadoTransaccionGestoPago;
import com.proyecto.servicios.config.PagosProperties;
import com.proyecto.servicios.entity.onboarding.Cuenta;
import com.proyecto.servicios.entity.pagos.BitacoraGestoPago;
import com.proyecto.servicios.entity.pagos.MovimientoCuenta;
import com.proyecto.servicios.entity.pagos.PagoServicio.RespuestaProveedor;
import com.proyecto.servicios.entity.pagos.PagoServicio;
import com.proyecto.servicios.enums.OperacionGestoPago;
import com.proyecto.servicios.enums.TipoMovimiento;
import com.proyecto.servicios.model.gestopago.MensajeTransaccionResponse;
import com.proyecto.servicios.model.gestopago.TransaccionResponse;
import com.proyecto.servicios.repositorys.onboarding.CuentaRepository;
import com.proyecto.servicios.repositorys.pagos.BitacoraGestoPagoRepository;
import com.proyecto.servicios.repositorys.pagos.MovimientoCuentaRepository;
import com.proyecto.servicios.repositorys.pagos.PagoServicioRepository;
import com.proyecto.servicios.service.correo.BandejaCorreo;
import com.proyecto.servicios.service.exception.PagoNoEncontradoException;
import com.proyecto.servicios.service.pagos.InterpreteRespuestaGestoPago.Dictamen;
import lombok.extern.slf4j.Slf4j;
import org.hibernate.Hibernate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;

/**
 * Segunda fase del pago: aplica la respuesta de sendTx o confirmTx en una sola transacción con la
 * fila del pago bloqueada. Registra la bitácora, cambia el estatus y, si el proveedor no aplicó la
 * venta, reintegra el saldo.
 *
 * <p>Garantías: un pago con resultado definitivo no vuelve a cambiar (una respuesta tardía solo
 * queda en la bitácora) y el reintegro ocurre a lo más una vez (además lo impide la llave única
 * {@code (pago_id, tipo)} de movimientos_cuenta).</p>
 */
@Slf4j
@Component
public class ProcesadorResultadoPago {

    private final PagoServicioRepository pagoRepository;
    private final CuentaRepository cuentaRepository;
    private final MovimientoCuentaRepository movimientoRepository;
    private final BitacoraGestoPagoRepository bitacoraRepository;
    private final InterpreteRespuestaGestoPago interprete;
    private final BandejaCorreo bandejaCorreo;
    private final PagosProperties pagosProperties;
    private final Clock clock;

    public ProcesadorResultadoPago(PagoServicioRepository pagoRepository,
                                   CuentaRepository cuentaRepository,
                                   MovimientoCuentaRepository movimientoRepository,
                                   BitacoraGestoPagoRepository bitacoraRepository,
                                   InterpreteRespuestaGestoPago interprete,
                                   BandejaCorreo bandejaCorreo,
                                   PagosProperties pagosProperties,
                                   Clock clock) {
        this.pagoRepository = pagoRepository;
        this.cuentaRepository = cuentaRepository;
        this.movimientoRepository = movimientoRepository;
        this.bitacoraRepository = bitacoraRepository;
        this.interprete = interprete;
        this.bandejaCorreo = bandejaCorreo;
        this.pagosProperties = pagosProperties;
        this.clock = clock;
    }

    @Transactional
    public PagoServicio procesar(Long pagoId, OperacionGestoPago operacion, ResultadoTransaccionGestoPago resultado) {
        PagoServicio pago = bloquear(pagoId);
        bitacoraRepository.save(new BitacoraGestoPago(pago, operacion, resultado.resultado(),
                resultado.solicitudBitacora(), resultado.respuestaBitacora(), resultado.codigo(),
                resultado.httpStatus(), resultado.detalleError(), resultado.duracionMs()));

        if (!pago.sinResultado()) {
            log.warn("Pago {}: respuesta de {} ignorada porque el pago ya está {}", pagoId, operacion, pago.getEstatus());
            return inicializado(pago);
        }

        OffsetDateTime ahora = OffsetDateTime.now(clock);
        Dictamen dictamen = interprete.dictaminar(operacion, resultado, pagoId);
        RespuestaProveedor respuesta = respuestaProveedor(resultado);
        switch (dictamen) {
            case APLICADO -> aplicar(pago, resultado.respuesta(), respuesta, ahora);
            case RECHAZADO, NO_PROCESADO -> {
                pago.rechazar(respuesta, ahora);
                reintegrar(pago);
            }
            case INDETERMINADO -> programarVerificacion(pago, operacion, respuesta, ahora);
        }
        log.info("Pago {}: {} -> {} (dictamen {}, código {})",
                pagoId, operacion, pago.getEstatus(), dictamen, resultado.codigo());
        return inicializado(pago);
    }

    /** Venció la vigencia de confirmTx sin certeza: el saldo sigue retenido y el caso pasa a aclaración. */
    @Transactional
    public PagoServicio enviarAConciliacionManual(Long pagoId) {
        PagoServicio pago = bloquear(pagoId);
        if (pago.sinResultado()) {
            pago.enviarAConciliacionManual(OffsetDateTime.now(clock));
            log.warn("Pago {}: venció la vigencia de confirmTx sin resultado; requiere conciliación manual", pagoId);
        }
        return inicializado(pago);
    }

    private void aplicar(PagoServicio pago, TransaccionResponse transaccion, RespuestaProveedor respuesta,
                         OffsetDateTime ahora) {
        MensajeTransaccionResponse mensaje = transaccion.getMensaje();
        String pin = mensaje == null ? null : textoLimpio(mensaje.getPin());
        String instrucciones = mensaje == null ? null : textoLimpio(mensaje.getLegend());
        pago.aplicar(transaccion.autorizacion(), transaccion.idTransaccionProveedor(), pin, instrucciones, respuesta, ahora);
        bandejaCorreo.encolarComprobante(pago);
    }

    private void reintegrar(PagoServicio pago) {
        if (movimientoRepository.existsByPago_IdAndTipo(pago.getId(), TipoMovimiento.REINTEGRO)) {
            log.error("Pago {}: ya tenía reintegro; no se repite", pago.getId());
            return;
        }
        Cuenta cuenta = cuentaRepository.bloquearPorId(pago.getCuenta().getId())
                .orElseThrow(() -> new IllegalStateException("No existe la cuenta del pago " + pago.getId()));
        cuenta.setSaldo(cuenta.getSaldo().add(pago.getTotal()));
        movimientoRepository.save(new MovimientoCuenta(cuenta, pago, TipoMovimiento.REINTEGRO, pago.getTotal()));
        log.info("Pago {}: total reintegrado a la cuenta {}", pago.getId(), cuenta.getId());
    }

    /**
     * Tras sendTx se espera lo que exige el proveedor (62 s). Tras cada confirmTx sin certeza la espera
     * se duplica hasta un tope, sin pasar del fin de la vigencia de confirmTx (24 h desde el envío).
     */
    private void programarVerificacion(PagoServicio pago, OperacionGestoPago operacion,
                                       RespuestaProveedor respuesta, OffsetDateTime ahora) {
        if (operacion == OperacionGestoPago.SEND_TX) {
            pago.programarVerificacion(pago.getFechaEnvio().plus(pagosProperties.esperaConfirmacion()), respuesta);
            return;
        }
        OffsetDateTime limite = pago.getFechaEnvio().plus(pagosProperties.vigenciaConfirmacion()).minusMinutes(1);
        Duration espera = esperaConBackoff(pago.getIntentosVerificacion());
        OffsetDateTime proxima = ahora.plus(espera).isAfter(limite) ? limite : ahora.plus(espera);
        if (!proxima.isAfter(ahora)) {
            pago.enviarAConciliacionManual(ahora);
            log.warn("Pago {}: sin resultado al cierre de la vigencia de confirmTx; requiere conciliación manual", pago.getId());
            return;
        }
        pago.reprogramarVerificacion(proxima, respuesta);
    }

    private Duration esperaConBackoff(int intentos) {
        Duration espera = pagosProperties.esperaConfirmacion().multipliedBy(1L << Math.min(intentos, 10));
        return espera.compareTo(pagosProperties.esperaMaximaVerificacion()) > 0
                ? pagosProperties.esperaMaximaVerificacion() : espera;
    }

    private PagoServicio bloquear(Long pagoId) {
        return pagoRepository.bloquearPorId(pagoId).orElseThrow(() -> new PagoNoEncontradoException(pagoId));
    }

    /** La respuesta se arma fuera de la transacción (open-in-view desactivado): se carga la cuenta aquí. */
    private static PagoServicio inicializado(PagoServicio pago) {
        Hibernate.initialize(pago.getCuenta());
        return pago;
    }

    private static RespuestaProveedor respuestaProveedor(ResultadoTransaccionGestoPago resultado) {
        if (resultado.respuesta() != null) {
            return new RespuestaProveedor(resultado.codigo(), resultado.respuesta().texto());
        }
        return new RespuestaProveedor(null, resultado.detalleError());
    }

    private static String textoLimpio(String texto) {
        return texto == null || texto.isBlank() ? null : texto.strip();
    }
}
