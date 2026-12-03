package com.proyecto.servicios.enums;

/**
 * Rol del usuario de acceso. Decide qué puede hacer con la API:
 *
 * <ul>
 *     <li>{@link #CLIENTE}: el titular. Solo consulta y modifica sus propios datos, cuentas y usuario, y
 *     es el único que paga servicios con sus cuentas. No crea cuentas, no cambia su estatus ni da de
 *     baja clientes.</li>
 *     <li>{@link #EJECUTIVO}: personal de la institución. Consulta y administra a todos los clientes,
 *     cuentas, usuarios y personas. No tiene cliente asociado y no realiza pagos.</li>
 * </ul>
 */
public enum Rol {
    CLIENTE,
    EJECUTIVO;

    /** Autoridad de Spring Security ({@code ROLE_CLIENTE}, {@code ROLE_EJECUTIVO}). */
    public String autoridad() {
        return "ROLE_" + name();
    }
}
