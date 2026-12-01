package com.proyecto.servicios.service;

import com.proyecto.servicios.model.PaginaResponse;
import com.proyecto.servicios.model.personas.ActualizacionPersonaRequest;
import com.proyecto.servicios.model.personas.ConsultaPersonasRequest;
import com.proyecto.servicios.model.personas.EliminacionPersonaRequest;
import com.proyecto.servicios.model.personas.PersonaResponse;
import com.proyecto.servicios.model.personas.RegistroPersonaRequest;

public interface PersonaService {

    PersonaResponse registrar(RegistroPersonaRequest request);

    /** Consulta única: id, nombre y apellidos, combinables. Sin criterios devuelve todas, paginadas. */
    PaginaResponse<PersonaResponse> consultar(ConsultaPersonasRequest consulta);

    PersonaResponse actualizar(ActualizacionPersonaRequest request);

    /** Elimina la persona y devuelve sus datos tal como estaban. */
    PersonaResponse eliminar(EliminacionPersonaRequest request);
}
