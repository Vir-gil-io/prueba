package com.proyecto.servicios.mapper;

import com.proyecto.servicios.entity.sf.Persona;
import com.proyecto.servicios.model.personas.ActualizacionPersonaRequest;
import com.proyecto.servicios.model.personas.PersonaResponse;
import com.proyecto.servicios.model.personas.RegistroPersonaRequest;
import com.proyecto.servicios.tools.NormalizadorTexto;
import org.springframework.stereotype.Component;

/** Convierte entre DTOs y la entidad {@link Persona}; los nombres se guardan normalizados. */
@Component
public class PersonaMapper {

    public Persona toEntity(RegistroPersonaRequest request) {
        Persona persona = new Persona();
        persona.setNombre(NormalizadorTexto.nombre(request.nombre()));
        persona.setApellidoPaterno(NormalizadorTexto.nombre(request.apellidoPaterno()));
        persona.setApellidoMaterno(NormalizadorTexto.nombre(request.apellidoMaterno()));
        return persona;
    }

    /** Aplica solo los campos enviados; un apellido materno vacío se elimina. */
    public void aplicarCambios(ActualizacionPersonaRequest request, Persona persona) {
        if (request.nombre() != null) {
            persona.setNombre(NormalizadorTexto.nombre(request.nombre()));
        }
        if (request.apellidoPaterno() != null) {
            persona.setApellidoPaterno(NormalizadorTexto.nombre(request.apellidoPaterno()));
        }
        if (request.apellidoMaterno() != null) {
            persona.setApellidoMaterno(NormalizadorTexto.nombre(request.apellidoMaterno()));
        }
    }

    public PersonaResponse toResponse(Persona persona) {
        return new PersonaResponse(
                persona.getId(),
                persona.getNombre(),
                persona.getApellidoPaterno(),
                persona.getApellidoMaterno(),
                persona.getFechaRegistro(),
                persona.getFechaActualizacion());
    }
}
