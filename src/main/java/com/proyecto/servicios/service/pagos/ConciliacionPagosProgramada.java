package com.proyecto.servicios.service.pagos;

import com.proyecto.servicios.service.ConciliacionPagoService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Ejecuta periódicamente la conciliación de pagos sin resultado. Se puede apagar con
 * {@code pagos.conciliacion.habilitada=false} (las pruebas la invocan directamente).
 */
@Component
@ConditionalOnProperty(prefix = "pagos.conciliacion", name = "habilitada", havingValue = "true", matchIfMissing = true)
public class ConciliacionPagosProgramada {

    private final ConciliacionPagoService conciliacionPagoService;

    public ConciliacionPagosProgramada(ConciliacionPagoService conciliacionPagoService) {
        this.conciliacionPagoService = conciliacionPagoService;
    }

    @Scheduled(initialDelayString = "${pagos.conciliacion.intervalo-ms:60000}",
            fixedDelayString = "${pagos.conciliacion.intervalo-ms:60000}")
    public void conciliar() {
        conciliacionPagoService.conciliarPendientes();
    }
}
