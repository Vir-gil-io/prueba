package com.proyecto.servicios.config;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

class CatalogoPropertiesTest {

    private static ValidatorFactory fabrica;
    private static Validator validador;

    @BeforeAll
    static void crearValidador() {
        fabrica = Validation.buildDefaultValidatorFactory();
        validador = fabrica.getValidator();
    }

    @AfterAll
    static void cerrarValidador() {
        fabrica.close();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "https://gestopago.portalventas.net/sistema/images/gestopago/servicios/{idServicio}.png",
            "https://cdn.ejemplo.mx/logos/{idServicio}",
            "https://cdn.ejemplo.mx/logo?id={idServicio}&v=2"})
    void plantillaHttpsConElMarcadorEsValida(String plantilla) {
        assertThat(validador.validate(propiedades(plantilla))).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "http://cdn.ejemplo.mx/logos/{idServicio}.png",
            "https://cdn.ejemplo.mx/logos/logo.png",
            "https://cdn.ejemplo.mx/logos/{idProducto}.png",
            "https://cdn.ejemplo.mx/{marca}/{idServicio}.png",
            "https://cdn.ejemplo.mx/mis logos/{idServicio}.png",
            "https://cdn.ejemplo.mx/{idServicio}.png\n"})
    void plantillaSinHttpsSinMarcadorOConOtrosMarcadoresOEspaciosSeRechaza(String plantilla) {
        assertThat(validador.validate(propiedades(plantilla)))
                .extracting(violacion -> violacion.getPropertyPath().toString())
                .containsExactly("urlLogos");
    }

    private static CatalogoProperties propiedades(String plantilla) {
        return new CatalogoProperties(plantilla, Duration.ofMinutes(10));
    }
}
