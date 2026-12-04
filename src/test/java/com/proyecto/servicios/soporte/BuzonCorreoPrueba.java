package com.proyecto.servicios.soporte;

import com.proyecto.servicios.service.correo.MensajeCorreo;
import com.proyecto.servicios.service.correo.NotificadorCorreo;
import com.proyecto.servicios.service.exception.CorreoNoDisponibleException;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Buzón en memoria que reemplaza al proveedor de correo en las pruebas de integración. Permite leer
 * los códigos enviados y simular una caída del proveedor sin crear otro contexto de Spring.
 */
public class BuzonCorreoPrueba implements NotificadorCorreo {

    private static final Pattern CODIGO = Pattern.compile("\\b(\\d{6})\\b");

    private final List<MensajeCorreo> mensajes = new ArrayList<>();
    private int fallosPendientes;
    private boolean envioDentroDeTransaccion;

    @Override
    public synchronized String enviar(MensajeCorreo mensaje) {
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            envioDentroDeTransaccion = true;
        }
        if (fallosPendientes > 0) {
            fallosPendientes--;
            throw new CorreoNoDisponibleException();
        }
        mensajes.add(mensaje);
        return "prueba-" + UUID.randomUUID();
    }

    /** El siguiente envío falla como si el proveedor no respondiera. */
    public synchronized void fallarSiguienteEnvio() {
        fallosPendientes = 1;
    }

    public synchronized List<MensajeCorreo> mensajesPara(String correo) {
        return mensajes.stream().filter(m -> m.destinatario().equalsIgnoreCase(correo)).toList();
    }

    /** Último código de 6 dígitos enviado al correo. */
    public synchronized String ultimoCodigoPara(String correo) {
        List<MensajeCorreo> recibidos = mensajesPara(correo);
        for (int i = recibidos.size() - 1; i >= 0; i--) {
            Matcher encontrado = CODIGO.matcher(recibidos.get(i).texto());
            if (encontrado.find()) {
                return encontrado.group(1);
            }
        }
        throw new IllegalStateException("No hay códigos enviados a " + correo);
    }

    /**
     * {@code true} si algún envío ocurrió con una transacción de base de datos abierta: mientras el
     * proveedor responde no se debe retener una conexión ni el bloqueo del desafío.
     */
    public synchronized boolean huboEnvioDentroDeTransaccion() {
        return envioDentroDeTransaccion;
    }

    public synchronized void limpiar() {
        mensajes.clear();
        fallosPendientes = 0;
        envioDentroDeTransaccion = false;
    }
}
