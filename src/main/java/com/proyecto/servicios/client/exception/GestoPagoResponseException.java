package com.proyecto.servicios.client.exception;

/**
 * Respuesta HTTP o de negocio no exitosa de GestoPago.
 * Conserva el código y el texto reportados por el proveedor para poder mostrarlos
 * en la respuesta de la API sin filtrar credenciales ni el XML completo.
 */
public class GestoPagoResponseException extends GestoPagoIntegrationException {

    private final String codigoProveedor;
    private final String mensajeProveedor;

    public GestoPagoResponseException(String message) {
        this(message, null, null);
    }

    public GestoPagoResponseException(String message, Throwable cause) {
        super(message, cause);
        this.codigoProveedor = null;
        this.mensajeProveedor = null;
    }

    public GestoPagoResponseException(String message, String codigoProveedor, String mensajeProveedor) {
        super(buildMessage(message, codigoProveedor, mensajeProveedor));
        this.codigoProveedor = codigoProveedor;
        this.mensajeProveedor = mensajeProveedor;
    }

    public String getCodigoProveedor() {
        return codigoProveedor;
    }

    public String getMensajeProveedor() {
        return mensajeProveedor;
    }

    private static String buildMessage(String message, String codigo, String texto) {
        StringBuilder sb = new StringBuilder(message);
        if (codigo != null) {
            sb.append(" (código ").append(codigo).append(")");
        }
        if (texto != null && !texto.isBlank()) {
            sb.append(" - ").append(texto);
        }
        return sb.toString();
    }
}
