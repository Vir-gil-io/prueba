package com.proyecto.servicios.controller;

import com.proyecto.servicios.model.PaginaResponse;
import com.proyecto.servicios.model.RespuestaApi;
import com.proyecto.servicios.model.personas.ActualizacionPersonaRequest;
import com.proyecto.servicios.model.personas.ConsultaPersonasRequest;
import com.proyecto.servicios.model.personas.EliminacionPersonaRequest;
import com.proyecto.servicios.model.personas.PersonaResponse;
import com.proyecto.servicios.model.personas.RegistroPersonaRequest;
import com.proyecto.servicios.service.PersonaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Personas del proyecto base, adaptadas a las mismas reglas que el resto de la API: antes usaba
 * rutas por verbo (/personasActualiza, /personasElimina), no validaba y respondía 200 aunque la
 * persona no existiera.
 */
@Tag(name = "Personas", description = "Alta, consulta, actualización y eliminación de personas (solo EJECUTIVO)")
@RestController
@RequestMapping(value = "/personas", produces = MediaType.APPLICATION_JSON_VALUE)
public class PersonaController {

    private final PersonaService personaService;

    public PersonaController(PersonaService personaService) {
        this.personaService = personaService;
    }

    @Operation(operationId = "registrarPersona", summary = "Registrar una persona")
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<RespuestaApi<PersonaResponse>> registrar(@Valid @RequestBody RegistroPersonaRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(RespuestaApi.exito("Persona registrada", personaService.registrar(request)));
    }

    @Operation(operationId = "consultarPersonas", summary = "Consultar personas",
            description = "Consulta única con criterios opcionales y combinables: id, nombre, apellidoPaterno y "
                    + "apellidoMaterno. Envíe {} para consultar todas. Resultado paginado.")
    @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(examples = {
            @ExampleObject(name = "Todas", value = "{}"),
            @ExampleObject(name = "Por nombre y apellido", value = "{\"nombre\": \"maria\", \"apellidoPaterno\": \"hernandez\"}")}))
    @PostMapping(value = "/consulta", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<RespuestaApi<PaginaResponse<PersonaResponse>>> consultar(
            @Valid @RequestBody ConsultaPersonasRequest consulta) {
        return ResponseEntity.ok(RespuestaApi.consulta(personaService.consultar(consulta)));
    }

    @Operation(operationId = "actualizarPersona", summary = "Actualizar parcialmente una persona", description = "El id va en el cuerpo; solo cambian los campos enviados.")
    @PatchMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<RespuestaApi<PersonaResponse>> actualizar(@Valid @RequestBody ActualizacionPersonaRequest request) {
        return ResponseEntity.ok(RespuestaApi.exito("Persona actualizada", personaService.actualizar(request)));
    }

    @Operation(operationId = "eliminarPersona", summary = "Eliminar una persona", description = "El id va en el cuerpo. Devuelve los datos de la persona eliminada.")
    @DeleteMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<RespuestaApi<PersonaResponse>> eliminar(@Valid @RequestBody EliminacionPersonaRequest request) {
        return ResponseEntity.ok(RespuestaApi.exito("Persona eliminada", personaService.eliminar(request)));
    }
}
