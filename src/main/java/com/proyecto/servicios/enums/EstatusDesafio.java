package com.proyecto.servicios.enums;

/** Estado del segundo paso de un inicio de sesión. */
public enum EstatusDesafio {
    /** Contraseña correcta; falta el segundo factor. */
    PENDIENTE,
    /** Segundo factor correcto, pero falta confirmar el reemplazo de la sesión activa. */
    VERIFICADO,
    /** Ya abrió una sesión; no sirve otra vez. */
    CONSUMIDO,
    /** Demasiados códigos incorrectos. */
    BLOQUEADO
}
