package com.proyecto.servicios.service.Impl;

import com.proyecto.servicios.entity.catalogo.CodigoPostalSepomex.Asentamiento;
import com.proyecto.servicios.entity.catalogo.CodigoPostalSepomex;
import com.proyecto.servicios.enums.EntidadFederativa;
import com.proyecto.servicios.model.catalogos.CodigoPostalResponse;
import com.proyecto.servicios.model.catalogos.ConsultaCodigoPostalRequest;
import com.proyecto.servicios.model.catalogos.EstadoResponse;
import com.proyecto.servicios.model.catalogos.PaisResponse;
import com.proyecto.servicios.repositorys.catalogo.CodigoPostalRepository;
import com.proyecto.servicios.service.CatalogoGeograficoService;
import com.proyecto.servicios.service.exception.CodigoPostalNoEncontradoException;
import com.proyecto.servicios.service.exception.CodigosPostalesNoDisponiblesException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;

import java.text.Collator;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Los países salen de los datos CLDR del JDK (ISO 3166-1 con nombres en español de México), sin
 * depender de un servicio externo; países y estados se calculan una sola vez al crear el bean. Los
 * códigos postales se leen del catálogo de SEPOMEX importado en MongoDB.
 */
@Slf4j
@Service
public class CatalogoGeograficoServiceImpl implements CatalogoGeograficoService {

    private static final Locale ESPANOL_MEXICO = Locale.forLanguageTag("es-MX");
    private static final String MEXICO = "MX";

    private final CodigoPostalRepository codigoPostalRepository;
    private final Comparator<String> alfabetico;
    private final List<PaisResponse> paises;
    private final List<EstadoResponse> estados;

    public CatalogoGeograficoServiceImpl(CodigoPostalRepository codigoPostalRepository) {
        this.codigoPostalRepository = codigoPostalRepository;
        Collator collator = Collator.getInstance(ESPANOL_MEXICO);
        this.alfabetico = collator::compare;
        List<PaisResponse> resto = Arrays.stream(Locale.getISOCountries())
                .filter(codigo -> !MEXICO.equals(codigo))
                .map(CatalogoGeograficoServiceImpl::pais)
                .sorted(Comparator.comparing(PaisResponse::nombre, alfabetico))
                .toList();
        this.paises = Stream.concat(Stream.of(pais(MEXICO)), resto.stream()).toList();
        this.estados = Arrays.stream(EntidadFederativa.values())
                .map(entidad -> new EstadoResponse(entidad.clave(), entidad.nombre(), entidad.codigoCurp()))
                .toList();
    }

    @Override
    public List<PaisResponse> paises() {
        return paises;
    }

    @Override
    public List<EstadoResponse> estados() {
        return estados;
    }

    @Override
    public CodigoPostalResponse codigoPostal(ConsultaCodigoPostalRequest request) {
        Optional<CodigoPostalSepomex> encontrado;
        try {
            encontrado = codigoPostalRepository.findById(request.codigoPostal().strip());
        } catch (DataAccessException exception) {
            log.error("No fue posible consultar los códigos postales en MongoDB ({})",
                    exception.getClass().getSimpleName());
            throw new CodigosPostalesNoDisponiblesException();
        }
        return encontrado.map(this::aResponse).orElseThrow(CodigoPostalNoEncontradoException::new);
    }

    private CodigoPostalResponse aResponse(CodigoPostalSepomex codigo) {
        List<Asentamiento> asentamientos = codigo.asentamientos() == null ? List.of() : codigo.asentamientos();
        return new CodigoPostalResponse(codigo.codigoPostal(), codigo.estado(), codigo.municipio(), codigo.ciudad(),
                asentamientos.stream()
                        .map(asentamiento -> new CodigoPostalResponse.AsentamientoResponse(
                                asentamiento.nombre(), asentamiento.tipo()))
                        .sorted(Comparator.comparing(CodigoPostalResponse.AsentamientoResponse::nombre,
                                Comparator.nullsLast(alfabetico)))
                        .toList());
    }

    private static PaisResponse pais(String codigo) {
        Locale region = new Locale.Builder().setRegion(codigo).build();
        return new PaisResponse(codigo, region.getDisplayCountry(ESPANOL_MEXICO));
    }
}
