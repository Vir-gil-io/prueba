package com.proyecto.servicios.enums;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class DatoPagoTest {

    @ParameterizedTest
    @CsvSource({"1,1,TELEFONO", "1,9,TELEFONO", "1,10,NINGUNO", "1,11,NINGUNO", "2,5,REFERENCIA", "4,5,NINGUNO",
            ",5,NINGUNO", "1,,TELEFONO"})
    void datoQuePideCadaProducto(Integer tipoFront, Integer idCatTipoServicio, DatoPago esperado) {
        assertThat(DatoPago.de(tipoFront, idCatTipoServicio)).isEqualTo(esperado);
    }

    @ParameterizedTest
    @CsvSource({"10,true", "11,true", "1,false", "9,false", ",false"})
    void soloLosTiposDiezYOnceSonCanjeables(Integer idCatTipoServicio, boolean esperado) {
        assertThat(DatoPago.canjeable(idCatTipoServicio)).isEqualTo(esperado);
    }
}
