package com.proyecto.servicios.service.Impl;

import com.proyecto.servicios.client.GestoPagoTransaccionClient;
import com.proyecto.servicios.client.ResultadoTransaccionGestoPago;
import com.proyecto.servicios.config.PagosProperties;
import com.proyecto.servicios.entity.pagos.PagoServicio;
import com.proyecto.servicios.enums.EstatusPago;
import com.proyecto.servicios.enums.OperacionGestoPago;
import com.proyecto.servicios.mapper.PagoServicioMapper;
import com.proyecto.servicios.repositorys.pagos.PagoServicioRepository;
import com.proyecto.servicios.service.ConciliacionPagoService;
import com.proyecto.servicios.service.exception.PagoNoEncontradoException;
import com.proyecto.servicios.service.pagos.ProcesadorResultadoPago;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * Concilia con {@code confirmTx.do} los pagos sin resultado definitivo. Reglas del proveedor:
 * confirmTx se invoca con exactamente los mismos parámetros que sendTx, no antes de 62 s después
 * del envío y nunca pasadas 24 h; vencido ese plazo el pago pasa a CONCILIACION_MANUAL.
 *
 * <p>Es seguro con varias instancias o ejecuciones simultáneas: confirmTx solo consulta, y el
 * resultado se aplica con la fila del pago bloqueada y solo si el pago sigue sin resultado.</p>
 */
@Slf4j
@Service
public class ConciliacionPagoServiceImpl implements ConciliacionPagoService {

    private final PagoServicioRepository pagoRepository;
    private final GestoPagoTransaccionClient transaccionClient;
    private final ProcesadorResultadoPago procesador;
    private final PagoServicioMapper pagoMapper;
    private final PagosProperties pagosProperties;
    private final Clock clock;

    public ConciliacionPagoServiceImpl(PagoServicioRepository pagoRepository,
                                       GestoPagoTransaccionClient transaccionClient,
                                       ProcesadorResultadoPago procesador,
                                       PagoServicioMapper pagoMapper,
                                       PagosProperties pagosProperties,
                                       Clock clock) {
        this.pagoRepository = pagoRepository;
        this.transaccionClient = transaccionClient;
        this.procesador = procesador;
        this.pagoMapper = pagoMapper;
        this.pagosProperties = pagosProperties;
        this.clock = clock;
    }

    @Override
    public int conciliarPendientes() {
        List<Long> ids = pagoRepository.idsPorVerificar(EstatusPago.SIN_RESULTADO, OffsetDateTime.now(clock),
                PageRequest.of(0, pagosProperties.conciliacion().lote()));
        if (ids.isEmpty()) {
            return 0;
        }
        log.info("Conciliación de pagos: {} por verificar", ids.size());
        for (Long id : ids) {
            try {
                conciliar(id);
            } catch (RuntimeException e) {
                // Un pago con problemas no detiene a los demás; se reintenta en la siguiente ejecución.
                log.error("No fue posible conciliar el pago {} ({}); se reintentará", id, e.getClass().getSimpleName());
            }
        }
        return ids.size();
    }

    @Override
    public void conciliar(Long pagoId) {
        PagoServicio pago = pagoRepository.findById(pagoId).orElseThrow(() -> new PagoNoEncontradoException(pagoId));
        OffsetDateTime ahora = OffsetDateTime.now(clock);
        if (!pago.sinResultado() || ahora.isBefore(pago.getFechaProximaVerificacion())) {
            return;
        }
        if (!ahora.isBefore(pago.getFechaEnvio().plus(pagosProperties.vigenciaConfirmacion()))) {
            procesador.enviarAConciliacionManual(pagoId);
            return;
        }
        if (!transaccionClient.configurado()) {
            log.warn("Pago {}: no se puede conciliar porque la integración con GestoPago no está configurada", pagoId);
            return;
        }
        ResultadoTransaccionGestoPago resultado = transaccionClient.confirmar(pagoMapper.toSolicitudGestoPago(pago));
        procesador.procesar(pagoId, OperacionGestoPago.CONFIRM_TX, resultado);
    }
}
