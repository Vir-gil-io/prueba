package com.proyecto.servicios.service.pagos;

import org.springframework.stereotype.Component;

import java.security.SecureRandom;

/**
 * Genera el UPC (Unique Payment Code) de cada venta: 15 caracteres, prefijo {@code OB} y 13
 * caracteres aleatorios de {@code [A-Z0-9]} (36^13 ≈ 1.7×10^20 combinaciones).
 *
 * <p>Es aleatorio y no un consecutivo de la base: la cuenta del distribuidor puede compartirse entre
 * ambientes (o reiniciarse la base de desarrollo) y un consecutivo repetido haría que el proveedor
 * rechazara como duplicada una venta legítima. La llave única de la base cubre la colisión teórica.</p>
 */
@Component
public class GeneradorUpc {

    static final String PREFIJO = "OB";
    static final int LONGITUD = 15;
    private static final char[] ALFABETO = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789".toCharArray();

    private final SecureRandom aleatorio = new SecureRandom();

    public String generar() {
        StringBuilder upc = new StringBuilder(LONGITUD).append(PREFIJO);
        while (upc.length() < LONGITUD) {
            upc.append(ALFABETO[aleatorio.nextInt(ALFABETO.length)]);
        }
        return upc.toString();
    }
}
