package com.proyecto.servicios.tools;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Normalización de datos antes de guardarlos o buscarlos, para que "José", " jose " y "JOSE"
 * se traten igual y las búsquedas por igualdad puedan usar los índices.
 */
public final class NormalizadorTexto {

    private static final Locale ES_MX = Locale.forLanguageTag("es-MX");
    private static final Pattern ESPACIOS = Pattern.compile("\\s+");
    private static final Pattern MARCAS_DIACRITICAS = Pattern.compile("\\p{M}");
    /** Marcador temporal para conservar la Ñ al quitar acentos. */
    private static final char MARCADOR_ENIE = '\u0000';

    private NormalizadorTexto() {
    }

    /** Nombres y apellidos: mayúsculas, sin acentos (se conserva la Ñ) y con espacios simples. */
    public static String nombre(String valor) {
        String texto = texto(valor);
        if (texto == null) {
            return null;
        }
        String mayusculas = texto.toUpperCase(ES_MX).replace('Ñ', MARCADOR_ENIE);
        String sinAcentos = MARCAS_DIACRITICAS.matcher(Normalizer.normalize(mayusculas, Normalizer.Form.NFD)).replaceAll("");
        return sinAcentos.replace(MARCADOR_ENIE, 'Ñ');
    }

    /** Claves como CURP o RFC: sin espacios y en mayúsculas. */
    public static String clave(String valor) {
        String texto = texto(valor);
        return texto == null ? null : texto.toUpperCase(ES_MX);
    }

    public static String correo(String valor) {
        String texto = texto(valor);
        return texto == null ? null : texto.toLowerCase(Locale.ROOT);
    }

    /** Recorta y colapsa espacios. Una cadena vacía se convierte en {@code null}. */
    public static String texto(String valor) {
        if (valor == null) {
            return null;
        }
        String recortado = ESPACIOS.matcher(valor.trim()).replaceAll(" ");
        return recortado.isEmpty() ? null : recortado;
    }

    /** Oculta el usuario del correo para registrarlo en logs: {@code j***@dominio.com}. */
    /**
     * Deja visibles solo los últimos 4 caracteres ({@code "•••• 8901"}) para cuentas, referencias y
     * teléfonos en correos y pantallas. Con 4 o menos no muestra nada; {@code null} sigue siendo null.
     */
    public static String enmascararFinal(String valor) {
        if (valor == null) {
            return null;
        }
        String limpio = valor.strip();
        return limpio.length() <= 4 ? "••••" : "•••• " + limpio.substring(limpio.length() - 4);
    }

    public static String enmascararCorreo(String correo) {
        if (correo == null || !correo.contains("@")) {
            return "***";
        }
        int arroba = correo.indexOf('@');
        return (arroba > 0 ? correo.charAt(0) : "") + "***" + correo.substring(arroba);
    }
}
