package com.proyecto.servicios.enums;

import java.util.Set;

/**
 * Dato que el cliente captura para pagar un servicio del catálogo. Lo calcula el servidor para que la web y
 * la app no repitan las reglas del proveedor.
 */
public enum DatoPago {

    /** Recargas: número celular de 10 dígitos. */
    TELEFONO,
    /** Pagos de servicio: la referencia del recibo. */
    REFERENCIA,
    /** Productos canjeables (el PIN llega en la respuesta) o servicios que no se pagan por aquí. */
    NINGUNO;

    static final int TIPO_FRONT_MONTO_FIJO = 1;
    static final int TIPO_FRONT_PAGO_SERVICIO = 2;

    /**
     * Tipos de servicio canjeables (tarjetas de regalo y entretenimiento). GestoPago los marca con
     * {@code tipoFront 1} como las recargas, pero no piden teléfono: {@code sendTx} recibe el fijo
     * {@code #1111111111} y devuelve un PIN. El catálogo no trae otra marca que los distinga.
     */
    private static final Set<Integer> TIPOS_SERVICIO_CANJEABLES = Set.of(10, 11);

    public static DatoPago de(Integer tipoFront, Integer idCatTipoServicio) {
        if (tipoFront == null) {
            return NINGUNO;
        }
        return switch (tipoFront) {
            case TIPO_FRONT_MONTO_FIJO -> canjeable(idCatTipoServicio) ? NINGUNO : TELEFONO;
            case TIPO_FRONT_PAGO_SERVICIO -> REFERENCIA;
            default -> NINGUNO;
        };
    }

    /** {@code Set.of(...).contains(null)} lanza excepción, por eso se revisa {@code null} antes. */
    public static boolean canjeable(Integer idCatTipoServicio) {
        return idCatTipoServicio != null && TIPOS_SERVICIO_CANJEABLES.contains(idCatTipoServicio);
    }
}
