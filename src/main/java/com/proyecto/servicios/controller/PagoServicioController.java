package com.proyecto.servicios.controller;

import com.proyecto.servicios.enums.EstatusPago;
import com.proyecto.servicios.model.PaginaResponse;
import com.proyecto.servicios.model.RespuestaApi;
import com.proyecto.servicios.model.pagos.ConsultaPagosRequest;
import com.proyecto.servicios.model.pagos.PagoServicioRequest;
import com.proyecto.servicios.model.pagos.PagoServicioResponse;
import com.proyecto.servicios.model.pagos.VerificacionPagoRequest;
import com.proyecto.servicios.security.UsuarioAutenticado;
import com.proyecto.servicios.service.PagoServicioService;
import com.proyecto.servicios.service.PagoServicioService.ResultadoPago;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Pagos de servicios", description = "Pagos de servicios y recargas con GestoPago (solo CLIENTE), con cargo a la cuenta "
        + "del cliente autenticado")
@RestController
@RequestMapping(value = "/pagos", produces = MediaType.APPLICATION_JSON_VALUE)
public class PagoServicioController {

    private final PagoServicioService pagoServicioService;

    public PagoServicioController(PagoServicioService pagoServicioService) {
        this.pagoServicioService = pagoServicioService;
    }

    @Operation(operationId = "pagarServicio", summary = "Pagar un servicio o una recarga",
            description = "Descuenta el total (monto + comisión del catálogo) de una cuenta del cliente autenticado y "
                    + "envía la venta a GestoPago. 201: pago aplicado. 202: el proveedor no confirmó a tiempo; el pago "
                    + "queda EN_VERIFICACION con el monto retenido y se concilia automáticamente. 200: la clave de "
                    + "idempotencia ya existía y se devuelve el pago original sin otro cargo. 422 PAGO_RECHAZADO o "
                    + "502 PAGO_NO_PROCESADO: no se aplicó y el monto ya se reintegró.")
    @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(examples = {
            @ExampleObject(name = "Pago de servicio (tipoFront 2)", value = "{\"claveIdempotencia\": "
                    + "\"7f1c2e9a-5b0d-4a8e-9f61-2c3d4e5f6a7b\", \"numeroCuenta\": \"1234567897\", \"idServicio\": 76, "
                    + "\"idProducto\": 205, \"referencia\": \"25720381\", \"monto\": 601.99}"),
            @ExampleObject(name = "Recarga (tipoFront 1)", value = "{\"claveIdempotencia\": "
                    + "\"0b8e4d2c-1a3f-4c5e-8d7b-6a5f4e3d2c1b\", \"numeroCuenta\": \"1234567897\", \"idServicio\": 133, "
                    + "\"idProducto\": 582, \"telefono\": \"5555555551\", \"monto\": 10.00}")}))
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<RespuestaApi<PagoServicioResponse>> pagar(
            @Valid @RequestBody PagoServicioRequest request,
            @Parameter(hidden = true) @AuthenticationPrincipal UsuarioAutenticado usuario) {
        ResultadoPago resultado = pagoServicioService.pagar(request, usuario);
        return ResponseEntity.status(estado(resultado)).body(RespuestaApi.exito(resultado.mensaje(), resultado.pago()));
    }

    @Operation(operationId = "consultarPagos", summary = "Consultar los pagos del cliente autenticado",
            description = "Consulta única con criterios opcionales y combinables: id (folio), numeroCuenta, estatus y "
                    + "rango de fechas. Envíe {} para consultar todos. Resultado paginado, los más recientes primero.")
    @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(examples = {
            @ExampleObject(name = "Todos", value = "{}"),
            @ExampleObject(name = "Por folio", value = "{\"id\": 1}"),
            @ExampleObject(name = "En verificación", value = "{\"estatus\": \"EN_VERIFICACION\"}"),
            @ExampleObject(name = "Por cuenta y fechas", value = "{\"numeroCuenta\": \"1234567897\", "
                    + "\"fechaDesde\": \"2026-01-01\", \"fechaHasta\": \"2026-12-31\", \"pagina\": 0, \"tamanio\": 20}")}))
    @PostMapping(value = "/consulta", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<RespuestaApi<PaginaResponse<PagoServicioResponse>>> consultar(
            @Valid @RequestBody ConsultaPagosRequest consulta,
            @Parameter(hidden = true) @AuthenticationPrincipal UsuarioAutenticado usuario) {
        return ResponseEntity.ok(RespuestaApi.consulta(pagoServicioService.consultar(consulta, usuario)));
    }

    @Operation(operationId = "verificarPago", summary = "Verificar con el proveedor un pago en verificación",
            description = "Para un pago PENDIENTE o EN_VERIFICACION consulta confirmTx de inmediato, siempre que ya "
                    + "hayan pasado los 62 s que exige el proveedor. Para cualquier otro estatus devuelve el pago.")
    @PostMapping(value = "/verificacion", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<RespuestaApi<PagoServicioResponse>> verificar(
            @Valid @RequestBody VerificacionPagoRequest request,
            @Parameter(hidden = true) @AuthenticationPrincipal UsuarioAutenticado usuario) {
        ResultadoPago resultado = pagoServicioService.verificar(request, usuario);
        return ResponseEntity.ok(RespuestaApi.exito(resultado.mensaje(), resultado.pago()));
    }

    /** 201 aplicado; 202 sin resultado definitivo (se concilia después); 200 si es una repetición idempotente. */
    private static HttpStatus estado(ResultadoPago resultado) {
        if (resultado.repetido()) {
            return HttpStatus.OK;
        }
        return resultado.pago().estatus() == EstatusPago.APLICADO ? HttpStatus.CREATED : HttpStatus.ACCEPTED;
    }
}
