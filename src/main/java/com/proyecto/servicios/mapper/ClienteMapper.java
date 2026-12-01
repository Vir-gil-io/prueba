package com.proyecto.servicios.mapper;

import com.proyecto.servicios.entity.onboarding.Cliente;
import com.proyecto.servicios.entity.onboarding.Domicilio;
import com.proyecto.servicios.model.onboarding.ActualizacionClienteRequest;
import com.proyecto.servicios.model.onboarding.ClienteResponse;
import com.proyecto.servicios.model.onboarding.ContactoDto;
import com.proyecto.servicios.model.onboarding.DatosPersonalesDto;
import com.proyecto.servicios.model.onboarding.DomicilioDto;
import com.proyecto.servicios.model.onboarding.InformacionLaboralDto;
import com.proyecto.servicios.model.onboarding.RegistroClienteRequest;
import com.proyecto.servicios.tools.NormalizadorTexto;
import org.springframework.stereotype.Component;

import java.util.function.Consumer;
import java.util.function.UnaryOperator;

import static com.proyecto.servicios.tools.NormalizadorTexto.clave;
import static com.proyecto.servicios.tools.NormalizadorTexto.correo;
import static com.proyecto.servicios.tools.NormalizadorTexto.nombre;
import static com.proyecto.servicios.tools.NormalizadorTexto.texto;

/**
 * Convierte entre los DTOs de la API y las entidades del cliente, normalizando los datos:
 * nombres en mayúsculas sin acentos, CURP/RFC en mayúsculas, correo en minúsculas y textos sin
 * espacios sobrantes. Así la unicidad y las búsquedas no dependen de cómo se capturó el dato.
 */
@Component
public class ClienteMapper {

    public Cliente toEntity(RegistroClienteRequest request) {
        DatosPersonalesDto personales = request.datosPersonales();
        ContactoDto contacto = request.contacto();
        InformacionLaboralDto laboral = request.informacionLaboral();

        Cliente cliente = new Cliente();
        cliente.setNombre(nombre(personales.nombre()));
        cliente.setSegundoNombre(nombre(personales.segundoNombre()));
        cliente.setApellidoPaterno(nombre(personales.apellidoPaterno()));
        cliente.setApellidoMaterno(nombre(personales.apellidoMaterno()));
        cliente.setFechaNacimiento(personales.fechaNacimiento());
        cliente.setCurp(clave(personales.curp()));
        cliente.setRfc(clave(personales.rfc()));
        cliente.setSexo(personales.sexo());
        cliente.setNacionalidad(nombre(personales.nacionalidad()));
        cliente.setEstadoCivil(personales.estadoCivil());
        cliente.setCorreo(correo(contacto.correo()));
        cliente.setTelefonoMovil(texto(contacto.telefonoMovil()));
        cliente.setTelefonoAlternativo(texto(contacto.telefonoAlternativo()));
        cliente.setOcupacion(texto(laboral.ocupacion()));
        cliente.setEmpresa(texto(laboral.empresa()));
        cliente.setIngresoMensual(laboral.ingresoMensual());
        cliente.asignarDomicilio(toEntity(request.domicilio()));
        return cliente;
    }

    /**
     * Aplica una actualización parcial: solo cambia los campos enviados. Un campo opcional enviado
     * como cadena vacía queda en {@code null}. El estado (activo) lo gestiona el servicio.
     */
    public void aplicarCambios(ActualizacionClienteRequest request, Cliente cliente) {
        ActualizacionClienteRequest.DatosPersonales personales = request.datosPersonales();
        if (personales != null) {
            asignar(personales.nombre(), cliente::setNombre, NormalizadorTexto::nombre);
            asignar(personales.segundoNombre(), cliente::setSegundoNombre, NormalizadorTexto::nombre);
            asignar(personales.apellidoPaterno(), cliente::setApellidoPaterno, NormalizadorTexto::nombre);
            asignar(personales.apellidoMaterno(), cliente::setApellidoMaterno, NormalizadorTexto::nombre);
            asignar(personales.nacionalidad(), cliente::setNacionalidad, NormalizadorTexto::nombre);
            if (personales.fechaNacimiento() != null) {
                cliente.setFechaNacimiento(personales.fechaNacimiento());
            }
            if (personales.sexo() != null) {
                cliente.setSexo(personales.sexo());
            }
            if (personales.estadoCivil() != null) {
                cliente.setEstadoCivil(personales.estadoCivil());
            }
        }

        ActualizacionClienteRequest.Contacto contacto = request.contacto();
        if (contacto != null) {
            asignar(contacto.correo(), cliente::setCorreo, NormalizadorTexto::correo);
            asignar(contacto.telefonoMovil(), cliente::setTelefonoMovil, NormalizadorTexto::texto);
            asignar(contacto.telefonoAlternativo(), cliente::setTelefonoAlternativo, NormalizadorTexto::texto);
        }

        ActualizacionClienteRequest.Domicilio cambiosDomicilio = request.domicilio();
        if (cambiosDomicilio != null) {
            Domicilio domicilio = cliente.getDomicilio();
            asignar(cambiosDomicilio.calle(), domicilio::setCalle, NormalizadorTexto::texto);
            asignar(cambiosDomicilio.numeroExterior(), domicilio::setNumeroExterior, NormalizadorTexto::texto);
            asignar(cambiosDomicilio.numeroInterior(), domicilio::setNumeroInterior, NormalizadorTexto::texto);
            asignar(cambiosDomicilio.colonia(), domicilio::setColonia, NormalizadorTexto::texto);
            asignar(cambiosDomicilio.municipio(), domicilio::setMunicipio, NormalizadorTexto::texto);
            asignar(cambiosDomicilio.estado(), domicilio::setEstado, NormalizadorTexto::texto);
            asignar(cambiosDomicilio.codigoPostal(), domicilio::setCodigoPostal, NormalizadorTexto::texto);
            asignar(cambiosDomicilio.pais(), domicilio::setPais, NormalizadorTexto::texto);
        }

        ActualizacionClienteRequest.InformacionLaboral laboral = request.informacionLaboral();
        if (laboral != null) {
            asignar(laboral.ocupacion(), cliente::setOcupacion, NormalizadorTexto::texto);
            asignar(laboral.empresa(), cliente::setEmpresa, NormalizadorTexto::texto);
            if (laboral.ingresoMensual() != null) {
                cliente.setIngresoMensual(laboral.ingresoMensual());
            }
        }
    }

    public ClienteResponse toResponse(Cliente cliente) {
        return new ClienteResponse(
                cliente.getId(),
                new DatosPersonalesDto(
                        cliente.getNombre(),
                        cliente.getSegundoNombre(),
                        cliente.getApellidoPaterno(),
                        cliente.getApellidoMaterno(),
                        cliente.getFechaNacimiento(),
                        cliente.getCurp(),
                        cliente.getRfc(),
                        cliente.getSexo(),
                        cliente.getNacionalidad(),
                        cliente.getEstadoCivil()),
                new ContactoDto(cliente.getCorreo(), cliente.getTelefonoMovil(), cliente.getTelefonoAlternativo()),
                toDto(cliente.getDomicilio()),
                new InformacionLaboralDto(cliente.getOcupacion(), cliente.getEmpresa(), cliente.getIngresoMensual()),
                cliente.isActivo(),
                cliente.getFechaRegistro(),
                cliente.getFechaActualizacion(),
                cliente.getFechaBaja());
    }

    private Domicilio toEntity(DomicilioDto dto) {
        Domicilio domicilio = new Domicilio();
        domicilio.setCalle(texto(dto.calle()));
        domicilio.setNumeroExterior(texto(dto.numeroExterior()));
        domicilio.setNumeroInterior(texto(dto.numeroInterior()));
        domicilio.setColonia(texto(dto.colonia()));
        domicilio.setMunicipio(texto(dto.municipio()));
        domicilio.setEstado(texto(dto.estado()));
        domicilio.setCodigoPostal(texto(dto.codigoPostal()));
        domicilio.setPais(texto(dto.pais()));
        return domicilio;
    }

    private DomicilioDto toDto(Domicilio domicilio) {
        return new DomicilioDto(
                domicilio.getCalle(),
                domicilio.getNumeroExterior(),
                domicilio.getNumeroInterior(),
                domicilio.getColonia(),
                domicilio.getMunicipio(),
                domicilio.getEstado(),
                domicilio.getCodigoPostal(),
                domicilio.getPais());
    }

    /** Asigna el valor normalizado solo si el campo vino en la petición. */
    private static void asignar(String valor, Consumer<String> setter, UnaryOperator<String> normalizar) {
        if (valor != null) {
            setter.accept(normalizar.apply(valor));
        }
    }
}
