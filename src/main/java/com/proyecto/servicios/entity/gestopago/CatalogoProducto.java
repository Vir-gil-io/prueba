package com.proyecto.servicios.entity.gestopago;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;

import java.math.BigDecimal;

/**
 * Documento de MongoDB que representa un producto del catálogo de GestoPago.
 *
 * <p>Los nombres de los campos coinciden con el CSV exportado por el proveedor para que
 * la importación y la lectura sean directas. La colección se usa como caché local del
 * catálogo, de modo que el frontend no dependa de la disponibilidad de la API externa.</p>
 */
@Getter
@Setter
@NoArgsConstructor
@Document(collection = "catalogo_productos")
public class CatalogoProducto {

    @Id
    private String id;

    @Field("servicio")
    private String servicio;

    @Field("nombreProducto")
    private String nombreProducto;

    @Field("idServicio")
    private Integer idServicio;

    @Field("idProducto")
    private Integer idProducto;

    @Field("idCatTipoServicio")
    private Integer idCatTipoServicio;

    @Field("tipoFront")
    private Integer tipoFront;

    @Field("hasDigitoVerificador")
    private Boolean hasDigitoVerificador;

    @Field("precio")
    private BigDecimal precio;

    @Field("showAyuda")
    private Boolean showAyuda;

    @Field("tipoReferencia")
    private String tipoReferencia;

    @Field("legend")
    private String legend;

    @Field("urlLogo")
    private String urlLogo;

    /** Clave funcional usada para evitar duplicados al sincronizar desde la API. */
    public String claveProducto() {
        return idServicio + ":" + idProducto;
    }
}
