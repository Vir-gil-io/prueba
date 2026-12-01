package com.proyecto.servicios.validacion;

import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Reglas de contraseña del negocio. Devuelve todas las reglas incumplidas a la vez para que el
 * usuario corrija la contraseña en un solo intento.
 */
@Component
public class PoliticaContrasena {

    static final int LONGITUD_MINIMA = 8;
    /** BCrypt solo considera los primeros 72 bytes: una contraseña más larga se truncaría en silencio. */
    static final int BYTES_MAXIMOS_BCRYPT = 72;

    private static final Pattern MAYUSCULA = Pattern.compile("\\p{Lu}");
    private static final Pattern MINUSCULA = Pattern.compile("\\p{Ll}");
    private static final Pattern NUMERO = Pattern.compile("\\p{Nd}");
    private static final Pattern ESPECIAL = Pattern.compile("[^\\p{L}\\p{N}\\s]");
    private static final Pattern ESPACIO = Pattern.compile("\\s");

    public List<String> incumplimientos(String contrasena) {
        List<String> errores = new ArrayList<>();
        if (contrasena == null || contrasena.isEmpty()) {
            errores.add("La contraseña es obligatoria");
            return errores;
        }
        if (contrasena.length() < LONGITUD_MINIMA) {
            errores.add("Debe tener al menos 8 caracteres");
        }
        if (contrasena.getBytes(StandardCharsets.UTF_8).length > BYTES_MAXIMOS_BCRYPT) {
            errores.add("No debe exceder 72 bytes");
        }
        if (!MAYUSCULA.matcher(contrasena).find()) {
            errores.add("Debe contener al menos una letra mayúscula");
        }
        if (!MINUSCULA.matcher(contrasena).find()) {
            errores.add("Debe contener al menos una letra minúscula");
        }
        if (!NUMERO.matcher(contrasena).find()) {
            errores.add("Debe contener al menos un número");
        }
        if (!ESPECIAL.matcher(contrasena).find()) {
            errores.add("Debe contener al menos un carácter especial");
        }
        if (ESPACIO.matcher(contrasena).find()) {
            errores.add("No debe contener espacios");
        }
        return errores;
    }
}
