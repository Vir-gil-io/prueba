package com.proyecto.servicios.mapper;

import com.proyecto.servicios.client.exception.GestoPagoResponseException;
import com.proyecto.servicios.model.gestopago.TransaccionResponse;
import jakarta.xml.bind.JAXBException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Respuestas tomadas de los ejemplos de la documentación de sendTx/confirmTx. */
class TransaccionXmlMapperTest {

    private TransaccionXmlMapper mapper;

    @BeforeEach
    void setUp() throws JAXBException {
        mapper = new TransaccionXmlMapper();
    }

    @Test
    void ventaExitosaDePagoDeServicio() {
        TransaccionResponse respuesta = mapper.map("""
                <?xml version='1.0' encoding='UTF-8'?>
                <RESPONSE>
                    <ID_TX>291620941</ID_TX>
                    <NUM_AUTORIZACION>100074211</NUM_AUTORIZACION>
                    <SALDO>154997.91</SALDO>
                    <COMISION>6.0</COMISION>
                    <SALDO_F>154,997.91</SALDO_F>
                    <COMISION_F>6</COMISION_F>
                    <FECHA>25/Feb/2022 18:59:34</FECHA>
                    <MONTO>937.99</MONTO>
                    <MENSAJE>
                        <CODIGO>01</CODIGO>
                        <TEXTO>Operacion realizada con exito</TEXTO>
                        <REFERENCIA>25720381</REFERENCIA>
                    </MENSAJE>
                </RESPONSE>""");

        assertThat(respuesta.codigo()).isEqualTo("01");
        assertThat(respuesta.autorizacion()).isEqualTo("100074211");
        assertThat(respuesta.idTransaccionProveedor()).isEqualTo(291620941L);
        assertThat(respuesta.getMensaje().getReferencia()).isEqualTo("25720381");
    }

    @Test
    void productoCanjeableTraePinEInstruccionesYLaBitacoraEnmascaraElPin() {
        String xml = """
                <RESPONSE>
                    <ID_TX>291676393</ID_TX>
                    <NUM_AUTORIZACION>65765544</NUM_AUTORIZACION>
                    <MENSAJE>
                        <CODIGO>01</CODIGO>
                        <PIN>40919958</PIN>
                        <legend><![CDATA[1. Visita el sitio <br>2. Ingresa el codigo]]></legend>
                        <TEXTO>Operacion realizada con exito</TEXTO>
                    </MENSAJE>
                </RESPONSE>""";

        TransaccionResponse respuesta = mapper.map(xml);

        assertThat(respuesta.getMensaje().getPin()).isEqualTo("40919958");
        assertThat(respuesta.getMensaje().getLegend()).contains("Ingresa el codigo");
        assertThat(respuesta.getMensaje().toString()).doesNotContain("40919958");
        assertThat(mapper.paraBitacora(xml)).contains("<PIN>****</PIN>").doesNotContain("40919958");
    }

    @Test
    void tiempoDeEsperaDelProveedorNoTraeAutorizacion() {
        TransaccionResponse respuesta = mapper.map("""
                <RESPONSE><NUM_AUTORIZACION>-1</NUM_AUTORIZACION>
                <MENSAJE><CODIGO>82</CODIGO><TEXTO>Tiempo de espera alcanzado</TEXTO></MENSAJE></RESPONSE>""");

        assertThat(respuesta.codigo()).isEqualTo("82");
        assertThat(respuesta.autorizacion()).isNull();
        assertThat(respuesta.idTransaccionProveedor()).isNull();
    }

    @Test
    void confirmTxInformaElIdDeLaVentaDentroDeMensaje() {
        TransaccionResponse aplicada = mapper.map("""
                <RESPONSE><NUM_AUTORIZACION>100024988</NUM_AUTORIZACION><MENSAJE><CODIGO>06</CODIGO>
                <TEXTO>La transaccion fue aplicada exitosamente.</TEXTO><ID_TX>291437188</ID_TX></MENSAJE></RESPONSE>""");
        TransaccionResponse noAplicada = mapper.map("""
                <RESPONSE><NUM_AUTORIZACION>0</NUM_AUTORIZACION><MENSAJE><CODIGO>70</CODIGO>
                <TEXTO>La transaccion no fue aplicada</TEXTO><ID_TX>-1</ID_TX></MENSAJE></RESPONSE>""");

        assertThat(aplicada.idTransaccionProveedor()).isEqualTo(291437188L);
        assertThat(aplicada.autorizacion()).isEqualTo("100024988");
        assertThat(noAplicada.codigo()).isEqualTo("70");
        assertThat(noAplicada.autorizacion()).isNull();
        assertThat(noAplicada.idTransaccionProveedor()).isNull();
    }

    @Test
    void rechazaDtdYEntidadesExternas() {
        String xxe = """
                <?xml version="1.0"?>
                <!DOCTYPE RESPONSE [<!ENTITY secreto SYSTEM "file:///etc/passwd">]>
                <RESPONSE><MENSAJE><CODIGO>01</CODIGO><TEXTO>&secreto;</TEXTO></MENSAJE></RESPONSE>""";

        assertThatThrownBy(() -> mapper.map(xxe))
                .isInstanceOf(GestoPagoResponseException.class)
                .hasMessageContaining("formato esperado");
    }

    @Test
    void respuestaVaciaOMalFormada() {
        assertThatThrownBy(() -> mapper.map(" ")).isInstanceOf(GestoPagoResponseException.class)
                .hasMessageContaining("vacía");
        assertThatThrownBy(() -> mapper.map("{\"success\":false}")).isInstanceOf(GestoPagoResponseException.class);
    }
}
