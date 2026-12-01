package com.proyecto.servicios.service.Impl;

import com.proyecto.servicios.entity.sf.Persona;
import com.proyecto.servicios.mapper.PersonaMapper;
import com.proyecto.servicios.model.PaginaResponse;
import com.proyecto.servicios.model.personas.ActualizacionPersonaRequest;
import com.proyecto.servicios.model.personas.ConsultaPersonasRequest;
import com.proyecto.servicios.model.personas.EliminacionPersonaRequest;
import com.proyecto.servicios.model.personas.PersonaResponse;
import com.proyecto.servicios.model.personas.RegistroPersonaRequest;
import com.proyecto.servicios.repositorys.sf.PersonaRepository;
import com.proyecto.servicios.service.PersonaService;
import com.proyecto.servicios.service.exception.PersonaNoEncontradaException;
import com.proyecto.servicios.service.exception.ValidacionException;
import com.proyecto.servicios.tools.NormalizadorTexto;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import static com.proyecto.servicios.repositorys.onboarding.OnboardingSpecifications.igual;

@Slf4j
@Service
public class PersonaServiceImpl implements PersonaService {

    private final PersonaRepository personaRepository;
    private final PersonaMapper personaMapper;

    public PersonaServiceImpl(PersonaRepository personaRepository, PersonaMapper personaMapper) {
        this.personaRepository = personaRepository;
        this.personaMapper = personaMapper;
    }

    @Override
    @Transactional
    public PersonaResponse registrar(RegistroPersonaRequest request) {
        Persona persona = personaRepository.saveAndFlush(personaMapper.toEntity(request));
        log.info("Persona registrada id={}", persona.getId());
        return personaMapper.toResponse(persona);
    }

    @Override
    @Transactional(readOnly = true)
    public PaginaResponse<PersonaResponse> consultar(ConsultaPersonasRequest consulta) {
        Specification<Persona> criterios = Specification
                .<Persona>where(igual("id", consulta.id()))
                .and(igual("nombre", NormalizadorTexto.nombre(consulta.nombre())))
                .and(igual("apellidoPaterno", NormalizadorTexto.nombre(consulta.apellidoPaterno())))
                .and(igual("apellidoMaterno", NormalizadorTexto.nombre(consulta.apellidoMaterno())));
        return PaginaResponse.de(
                personaRepository.findAll(criterios, consulta.paginacion(Sort.by("id"))),
                personaMapper::toResponse);
    }

    @Override
    @Transactional
    public PersonaResponse actualizar(ActualizacionPersonaRequest request) {
        if (request.estaVacia()) {
            throw new ValidacionException("Debe enviar al menos un campo a modificar además del id");
        }
        Persona persona = buscar(request.id());
        personaMapper.aplicarCambios(request, persona);
        // El flush asigna la fecha de actualización antes de construir la respuesta.
        personaRepository.saveAndFlush(persona);
        return personaMapper.toResponse(persona);
    }

    @Override
    @Transactional
    public PersonaResponse eliminar(EliminacionPersonaRequest request) {
        Persona persona = buscar(request.id());
        PersonaResponse eliminada = personaMapper.toResponse(persona);
        personaRepository.delete(persona);
        log.info("Persona eliminada id={}", persona.getId());
        return eliminada;
    }

    private Persona buscar(Integer id) {
        return personaRepository.findById(id).orElseThrow(() -> new PersonaNoEncontradaException(id));
    }
}
