package com.proyecto.servicios.model.onboarding;

import java.time.OffsetDateTime;

public record ClienteResponse(
        Integer id,
        DatosPersonalesDto datosPersonales,
        ContactoDto contacto,
        DomicilioDto domicilio,
        InformacionLaboralDto informacionLaboral,
        boolean activo,
        OffsetDateTime fechaRegistro,
        OffsetDateTime fechaActualizacion,
        OffsetDateTime fechaBaja) {
}
