package com.proyecto.servicios.service.pagos;

import com.proyecto.servicios.client.ResultadoTransaccionGestoPago;
import com.proyecto.servicios.config.PagosProperties;
import com.proyecto.servicios.entity.gestopago.CatalogoProducto;
import com.proyecto.servicios.entity.onboarding.Cliente;
import com.proyecto.servicios.entity.onboarding.Cuenta;
import com.proyecto.servicios.entity.pagos.PagoServicio;
import com.proyecto.servicios.enums.EstatusCuenta;
import com.proyecto.servicios.enums.EstatusPago;
import com.proyecto.servicios.enums.ResultadoInvocacion;
import com.proyecto.servicios.enums.Rol;
import com.proyecto.servicios.model.gestopago.MensajeTransaccionResponse;
import com.proyecto.servicios.model.gestopago.TransaccionResponse;
import com.proyecto.servicios.model.pagos.PagoServicioRequest;
import com.proyecto.servicios.onboarding.DatosPrueba;
import com.proyecto.servicios.security.UsuarioAutenticado;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

/** Datos de prueba de los pagos de servicios (sin Spring). */
public final class DatosPago {

    public static final Instant AHORA = Instant.parse("2026-06-15T18:00:00Z");
    public static final Clock RELOJ = Clock.fixed(AHORA, ZoneOffset.UTC);
    public static final String CLAVE = "7f1c2e9a-5b0d-4a8e-9f61-2c3d4e5f6a7b";
    public static final String NUMERO_CUENTA = "1234567897";

    private DatosPago() {
    }

    public static OffsetDateTime ahora() {
        return OffsetDateTime.now(RELOJ);
    }

    public static PagosProperties propiedades() {
        return new PagosProperties(new BigDecimal("10000.00"), new BigDecimal("20000.00"),
                Duration.ofMinutes(15), Duration.ofHours(24), Duration.ofSeconds(62), Duration.ofHours(24),
                Duration.ofMinutes(30), Duration.ofMinutes(3), new PagosProperties.Conciliacion(true, 50));
    }

    public static UsuarioAutenticado usuario(Integer clienteId) {
        return new UsuarioAutenticado(20, clienteId, DatosPrueba.CORREO, Rol.CLIENTE);
    }

    public static Cuenta cuenta(Integer clienteId, String saldo) {
        Cliente cliente = DatosPrueba.cliente(clienteId);
        return DatosPrueba.cuenta(cliente, EstatusCuenta.ACTIVA, saldo);
    }

    /** Pago de servicio CFE-like: tipoFront 2, el precio del catálogo es la comisión. */
    public static CatalogoProducto productoServicio() {
        return producto(76, 205, 2, 5, "10.0", "b");
    }

    /** Recarga de tiempo aire: tipoFront 1, precio final 10.00. */
    public static CatalogoProducto productoRecarga() {
        return producto(133, 582, 1, 2, "10.0", "a");
    }

    /** Producto canjeable (PIN): tipoFront 1 con idCatTipoServicio 11. */
    public static CatalogoProducto productoCanjeable() {
        return producto(178, 7030, 1, 11, "300.0", "a");
    }

    public static CatalogoProducto producto(int idServicio, int idProducto, Integer tipoFront, Integer idCat,
                                            String precio, String tipoReferencia) {
        CatalogoProducto producto = new CatalogoProducto();
        producto.setId("doc-" + idServicio + "-" + idProducto);
        producto.setIdServicio(idServicio);
        producto.setIdProducto(idProducto);
        producto.setTipoFront(tipoFront);
        producto.setIdCatTipoServicio(idCat);
        producto.setPrecio(precio == null ? null : new BigDecimal(precio));
        producto.setTipoReferencia(tipoReferencia);
        producto.setServicio("Servicio " + idServicio);
        producto.setNombreProducto("Producto " + idProducto);
        return producto;
    }

    public static PagoServicioRequest solicitudServicio(String monto) {
        return new PagoServicioRequest(CLAVE, NUMERO_CUENTA, 76, 205, "25720381", null, new BigDecimal(monto));
    }

    public static PagoServicioRequest solicitudRecarga(String telefono, String monto) {
        return new PagoServicioRequest(CLAVE, NUMERO_CUENTA, 133, 582, null, telefono, new BigDecimal(monto));
    }

    /** Pago de servicio PENDIENTE de 601.99 + 10.00 de comisión, ya descontado de la cuenta. */
    public static PagoServicio pagoPendiente(Cuenta cuenta) {
        PagoServicio pago = new PagoServicio();
        pago.setId(100L);
        pago.setCuenta(cuenta);
        pago.setClienteId(cuenta.getCliente().getId());
        pago.setClaveIdempotencia(CLAVE);
        pago.setIdServicio(76);
        pago.setIdProducto(205);
        pago.setServicio("Servicio 76");
        pago.setProducto("Producto 205");
        pago.setMonto(new BigDecimal("601.99"));
        pago.setComision(new BigDecimal("10.00"));
        pago.setTotal(new BigDecimal("611.99"));
        pago.setTelefono("1111111111");
        pago.setReferencia("25720381");
        pago.setUpc("OBABCDEFGHIJKLM");
        pago.setHoraLocal("20260615120000");
        pago.setUnidad("ONBOARDING");
        pago.setEstatus(EstatusPago.PENDIENTE);
        pago.setFechaEnvio(ahora());
        pago.setFechaProximaVerificacion(ahora().plusMinutes(3));
        return pago;
    }

    public static ResultadoTransaccionGestoPago respondida(String codigo, String autorizacion, String idTx) {
        MensajeTransaccionResponse mensaje = new MensajeTransaccionResponse();
        mensaje.setCodigo(codigo);
        mensaje.setTexto("Texto del proveedor " + codigo);
        TransaccionResponse respuesta = new TransaccionResponse();
        respuesta.setMensaje(mensaje);
        respuesta.setNumeroAutorizacion(autorizacion);
        respuesta.setIdTransaccion(idTx);
        return new ResultadoTransaccionGestoPago(ResultadoInvocacion.RESPONDIDA, respuesta, "{}", "<RESPONSE/>", 200, null, 15);
    }

    public static ResultadoTransaccionGestoPago sinConfirmar() {
        return new ResultadoTransaccionGestoPago(ResultadoInvocacion.SIN_CONFIRMAR, null, "{}", null, null,
                "Timeout al invocar el servicio externo", 65000);
    }

    public static ResultadoTransaccionGestoPago noProcesada() {
        return new ResultadoTransaccionGestoPago(ResultadoInvocacion.NO_PROCESADA, null, "{}",
                "{\"success\":false,\"token\":\"EXPIRED\"}", 403,
                "Autenticación rechazada por el servicio externo (HTTP 403)", 120);
    }
}
