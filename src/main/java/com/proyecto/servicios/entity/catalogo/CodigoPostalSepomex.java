package com.proyecto.servicios.entity.catalogo;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.util.List;

/**
 * Código postal del catálogo de SEPOMEX en MongoDB, cargado con {@code importCodigosPostales}. Se llama
 * así para no confundirse con la anotación de validación {@code @CodigoPostal}. Solo se lee.
 *
 * @param ciudad vacía en muchos códigos rurales
 */
@Document(collection = "codigos_postales")
public record CodigoPostalSepomex(
        @Id String codigoPostal,
        String estado,
        String municipio,
        String ciudad,
        List<Asentamiento> asentamientos) {

    /** Colonia, fraccionamiento, ranchería... con su zona (Urbano o Rural). */
    public record Asentamiento(String nombre, String tipo, String zona) {
    }
}
