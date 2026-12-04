package com.proyecto.servicios.enums;

import java.util.Set;

/**
 * Grupos del catálogo para el front, armados con el {@code idCatTipoServicio} de GestoPago. El orden de
 * declaración es el orden en que se presentan. Un tipo que el proveedor agregue después cae en
 * {@link #SERVICIOS} hasta que se clasifique aquí.
 */
public enum GrupoCatalogo {

    RECARGAS("Recargas", 1, 2, 3, 4, 6, 12, 13, 17, 19),
    SERVICIOS("Servicios", 5, 15),
    TARJETAS("Tarjetas y entretenimiento", 9, 10, 11, 16),
    AUTOPISTAS("Autopistas y transporte", 18),
    GOBIERNO("Gobierno", 7),
    FINANCIEROS("Financieros y seguros", 8, 14);

    private final String nombre;
    private final Set<Integer> idsTipoServicio;

    GrupoCatalogo(String nombre, Integer... idsTipoServicio) {
        this.nombre = nombre;
        this.idsTipoServicio = Set.of(idsTipoServicio);
    }

    /** Nombre para mostrar en web y en la app. */
    public String nombre() {
        return nombre;
    }

    public static GrupoCatalogo de(Integer idCatTipoServicio) {
        if (idCatTipoServicio == null) {
            return SERVICIOS;
        }
        for (GrupoCatalogo grupo : values()) {
            if (grupo.idsTipoServicio.contains(idCatTipoServicio)) {
                return grupo;
            }
        }
        return SERVICIOS;
    }
}
