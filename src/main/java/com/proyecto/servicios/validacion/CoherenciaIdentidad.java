package com.proyecto.servicios.validacion;

import com.proyecto.servicios.enums.Sexo;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Reglas que relacionan la CURP y el RFC con la fecha de nacimiento y el sexo. Los métodos de
 * comparación suponen un valor con formato válido: revíselo antes con {@link #curpConFormato} o
 * {@link #rfcConFormato}.
 */
public final class CoherenciaIdentidad {

    private static final Pattern CURP = Pattern.compile(Curp.REGEX, Pattern.CASE_INSENSITIVE);
    private static final Pattern RFC = Pattern.compile(Rfc.REGEX, Pattern.CASE_INSENSITIVE);
    private static final DateTimeFormatter AAMMDD = DateTimeFormatter.ofPattern("yyMMdd");
    private static final int RFC_PERSONA_FISICA = 13;

    private CoherenciaIdentidad() {
    }

    public static boolean curpConFormato(String curp) {
        return curp != null && CURP.matcher(curp).matches();
    }

    public static boolean rfcConFormato(String rfc) {
        return rfc != null && RFC.matcher(rfc).matches();
    }

    /**
     * Posiciones 5 a 10 = AAMMDD. La posición 17 distingue el siglo: un dígito para nacidos antes de
     * 2000 y una letra desde 2000.
     */
    public static boolean curpCoincideConFecha(String curp, LocalDate fecha) {
        String valor = curp.toUpperCase(Locale.ROOT);
        if (!valor.substring(4, 10).equals(fecha.format(AAMMDD))) {
            return false;
        }
        char siglo = valor.charAt(16);
        return fecha.getYear() < 2000 ? Character.isDigit(siglo) : Character.isLetter(siglo);
    }

    /** Posición 11: H, M o X, igual que {@link Sexo}. */
    public static boolean curpCoincideConSexo(String curp, Sexo sexo) {
        return Character.toUpperCase(curp.charAt(10)) == sexo.name().charAt(0);
    }

    /** AAMMDD en las posiciones 5 a 10 con 13 caracteres (persona física) o 4 a 9 con 12. */
    public static boolean rfcCoincideConFecha(String rfc, LocalDate fecha) {
        String valor = rfc.toUpperCase(Locale.ROOT);
        int inicio = valor.length() == RFC_PERSONA_FISICA ? 4 : 3;
        return valor.substring(inicio, inicio + 6).equals(fecha.format(AAMMDD));
    }
}
