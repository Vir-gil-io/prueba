package com.proyecto.servicios.enums;

/**
 * Cómo se envían los correos. {@code BREVO} usa la API HTTP de Brevo (Render bloquea SMTP);
 * {@code ARCHIVO} los escribe en un archivo local para las pruebas funcionales y nunca se usa en producción.
 */
public enum ProveedorCorreo {
    BREVO,
    ARCHIVO
}
