package com.proyecto.servicios.mapper;

import com.proyecto.servicios.client.exception.GestoPagoResponseException;
import com.proyecto.servicios.model.gestopago.ProductListResponse;
import jakarta.xml.bind.JAXBException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProductListXmlMapperTest {

    private ProductListXmlMapper mapper;

    @BeforeEach
    void setUp() throws JAXBException {
        mapper = new ProductListXmlMapper();
    }

    @Test
    void map_cuandoElXmlEsValido_convierteMensajeYProductos() {
        String xml = """
                <?xml version='1.0' encoding='UTF-8'?>
                <RESPONSE>
                    <MENSAJE>
                        <CODIGO>01</CODIGO>
                        <TEXTO>Operacion realizada con exito</TEXTO>
                    </MENSAJE>
                    <PRODUCTOS>
                        <producto servicio='Amazon' producto='Amazon $100' idServicio='71' idProducto='200'
                                  idCatTipoServicio='10' tipoFront='1' hasDigitoVerificador='false'
                                  precio='100.0' showAyuda='false' tipoReferencia='a'>
                            <legend><![CDATA[Instrucciones de uso]]></legend>
                        </producto>
                    </PRODUCTOS>
                </RESPONSE>
                """;

        ProductListResponse respuesta = mapper.map(xml);

        assertThat(respuesta.isSuccessful()).isTrue();
        assertThat(respuesta.getProductos()).hasSize(1);
        assertThat(respuesta.getProductos().get(0).getIdProducto()).isEqualTo(200);
        assertThat(respuesta.getProductos().get(0).getPrecio().toPlainString()).isEqualTo("100.0");
        assertThat(respuesta.getProductos().get(0).getLegend()).isEqualTo("Instrucciones de uso");
    }

    @Test
    void map_cuandoElXmlEsInvalido_lanzaResponseException() {
        assertThatThrownBy(() -> mapper.map("<RESPONSE><PRODUCTOS>"))
                .isInstanceOf(GestoPagoResponseException.class)
                .hasMessageContaining("formato esperado");
    }

    @Test
    void map_cuandoElXmlEstaVacio_lanzaResponseException() {
        assertThatThrownBy(() -> mapper.map("   "))
                .isInstanceOf(GestoPagoResponseException.class)
                .hasMessageContaining("vacía");
    }
}
