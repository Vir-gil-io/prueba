package com.proyecto.servicios.service.Impl;

import com.proyecto.servicios.entity.catalogo.CodigoPostalSepomex.Asentamiento;
import com.proyecto.servicios.entity.catalogo.CodigoPostalSepomex;
import com.proyecto.servicios.model.catalogos.CodigoPostalResponse;
import com.proyecto.servicios.model.catalogos.ConsultaCodigoPostalRequest;
import com.proyecto.servicios.model.catalogos.EstadoResponse;
import com.proyecto.servicios.model.catalogos.PaisResponse;
import com.proyecto.servicios.repositorys.catalogo.CodigoPostalRepository;
import com.proyecto.servicios.service.exception.CodigoPostalNoEncontradoException;
import com.proyecto.servicios.service.exception.CodigosPostalesNoDisponiblesException;
import com.proyecto.servicios.validacion.Curp;
import com.proyecto.servicios.validacion.NombreLugar;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;

import java.text.Collator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CatalogoGeograficoServiceImplTest {

    private static ValidatorFactory factory;
    private static Validator validator;

    private final CodigoPostalRepository codigosPostales = mock(CodigoPostalRepository.class);
    private final CatalogoGeograficoServiceImpl service = new CatalogoGeograficoServiceImpl(codigosPostales);

    record Lugar(@NombreLugar String nombre) {
    }

    @BeforeAll
    static void crearValidador() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void cerrar() {
        factory.close();
    }

    @Test
    void todosLosPaisesPasanLaValidacionDeNombreLugar() {
        assertThat(service.paises()).allSatisfy(pais ->
                assertThat(validator.validate(new Lugar(pais.nombre()))).as(pais.nombre()).isEmpty());
    }

    @Test
    void mexicoVaPrimero() {
        assertThat(service.paises().get(0)).isEqualTo(new PaisResponse("MX", "México"));
    }

    @Test
    void incluyePaisesEnEspanolSinDuplicados() {
        List<PaisResponse> paises = service.paises();

        assertThat(paises).contains(new PaisResponse("ES", "España"), new PaisResponse("US", "Estados Unidos"))
                .hasSizeGreaterThan(240);
        assertThat(paises).extracting(PaisResponse::codigo).doesNotHaveDuplicates();
        assertThat(paises).extracting(PaisResponse::nombre).doesNotHaveDuplicates();
    }

    @Test
    void restoOrdenadoAlfabeticamente() {
        List<PaisResponse> paises = service.paises();
        List<String> resto = paises.subList(1, paises.size()).stream().map(PaisResponse::nombre).toList();

        assertThat(resto).isSortedAccordingTo(Collator.getInstance(Locale.forLanguageTag("es-MX")));
        assertThat(service.paises()).as("la lista se calcula una sola vez").isSameAs(paises);
    }

    @Test
    void estadosSonTreintaYDosConSuCodigoCurp() {
        List<EstadoResponse> estados = service.estados();

        assertThat(estados).hasSize(32);
        assertThat(estados.get(0)).isEqualTo(new EstadoResponse("01", "Aguascalientes", "AS"));
        assertThat(estados.get(8)).isEqualTo(new EstadoResponse("09", "Ciudad de México", "DF"));
        assertThat(estados.get(31)).isEqualTo(new EstadoResponse("32", "Zacatecas", "ZS"));
        assertThat(estados).extracting(EstadoResponse::clave)
                .containsExactlyElementsOf(IntStream.rangeClosed(1, 32).mapToObj(n -> String.format("%02d", n)).toList());
    }

    @Test
    void codigosCurpCoincidenConLaExpresionDeLaCurp() {
        Matcher grupo = Pattern.compile("\\(((?:[A-Z]{2}\\|)+[A-Z]{2})\\)").matcher(Curp.REGEX);
        assertThat(grupo.find()).isTrue();
        Set<String> deLaCurp = Set.of(grupo.group(1).split("\\|"));

        Set<String> deLosEstados = service.estados().stream().map(EstadoResponse::codigoCurp).collect(Collectors.toSet());

        assertThat(deLosEstados).hasSize(32);
        assertThat(deLaCurp).as("la CURP acepta los 32 estados y NE (nacido en el extranjero)")
                .containsExactlyInAnyOrderElementsOf(Stream.concat(deLosEstados.stream(), Stream.of("NE")).toList());
    }

    // ------------------------------------------------------------------ códigos postales (datos inventados)

    @Test
    void codigoPostalEncontradoDevuelveAsentamientosOrdenados() {
        when(codigosPostales.findById("99001")).thenReturn(Optional.of(new CodigoPostalSepomex("99001",
                "Estado Ficticio", "Villa Inventada", "Ciudad Ficticia", List.of(
                        new Asentamiento("Peña Blanca", "Colonia", "Urbano"),
                        new Asentamiento("Arboledas del Sur", "Fraccionamiento", "Urbano"),
                        new Asentamiento("Ánimas", "Barrio", "Urbano")))));

        CodigoPostalResponse respuesta = service.codigoPostal(new ConsultaCodigoPostalRequest("99001"));

        assertThat(respuesta.codigoPostal()).isEqualTo("99001");
        assertThat(respuesta.estado()).isEqualTo("Estado Ficticio");
        assertThat(respuesta.municipio()).isEqualTo("Villa Inventada");
        assertThat(respuesta.ciudad()).isEqualTo("Ciudad Ficticia");
        assertThat(respuesta.asentamientos()).extracting(CodigoPostalResponse.AsentamientoResponse::nombre)
                .containsExactly("Ánimas", "Arboledas del Sur", "Peña Blanca");
        assertThat(respuesta.asentamientos().get(0).tipo()).isEqualTo("Barrio");
    }

    @Test
    void codigoPostalInexistenteLanzaNoEncontrado() {
        when(codigosPostales.findById("99999")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.codigoPostal(new ConsultaCodigoPostalRequest("99999")))
                .isInstanceOf(CodigoPostalNoEncontradoException.class)
                .hasMessage("No encontramos este código postal");
    }

    @Test
    void errorDeMongoLanzaCatalogoNoDisponible() {
        when(codigosPostales.findById("99001")).thenThrow(new DataAccessResourceFailureException("sin conexión"));

        assertThatThrownBy(() -> service.codigoPostal(new ConsultaCodigoPostalRequest("99001")))
                .isInstanceOf(CodigosPostalesNoDisponiblesException.class);
    }
}
