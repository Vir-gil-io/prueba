package com.proyecto.servicios.model.onboarding;

import java.time.LocalDate;

/** Filtros opcionales de la consulta de clientes; los nulos no se aplican. */
public record FiltroClientes(
        String nombre,
        String apellidoPaterno,
        String apellidoMaterno,
        Boolean activo,
        LocalDate fechaDesde,
        LocalDate fechaHasta) {
}
