package com.proyecto.servicios.model.catalogos;

/** Entidad federativa con su clave INEGI ("01" a "32") y el código de dos letras de la CURP. */
public record EstadoResponse(String clave, String nombre, String codigoCurp) {
}
