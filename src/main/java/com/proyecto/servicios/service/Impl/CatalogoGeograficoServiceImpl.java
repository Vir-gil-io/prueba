package com.proyecto.servicios.service.Impl;

import com.proyecto.servicios.enums.EntidadFederativa;
import com.proyecto.servicios.model.catalogos.EstadoResponse;
import com.proyecto.servicios.model.catalogos.PaisResponse;
import com.proyecto.servicios.service.CatalogoGeograficoService;
import org.springframework.stereotype.Service;

import java.text.Collator;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/**
 * Los países salen de los datos CLDR del JDK (ISO 3166-1 con nombres en español de México), sin
 * depender de un servicio externo. Ambas listas se calculan una sola vez al crear el bean.
 */
@Service
public class CatalogoGeograficoServiceImpl implements CatalogoGeograficoService {

    private static final Locale ESPANOL_MEXICO = Locale.forLanguageTag("es-MX");
    private static final String MEXICO = "MX";

    private final List<PaisResponse> paises;
    private final List<EstadoResponse> estados;

    public CatalogoGeograficoServiceImpl() {
        Collator alfabetico = Collator.getInstance(ESPANOL_MEXICO);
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

    private static PaisResponse pais(String codigo) {
        Locale region = new Locale.Builder().setRegion(codigo).build();
        return new PaisResponse(codigo, region.getDisplayCountry(ESPANOL_MEXICO));
    }
}
