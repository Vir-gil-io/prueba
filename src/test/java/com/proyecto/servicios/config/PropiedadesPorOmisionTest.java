package com.proyecto.servicios.config;

import com.proyecto.servicios.client.GestoPagoTransaccionFeignClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.core.io.support.ResourcePropertySource;
import org.springframework.mock.env.MockEnvironment;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Valores de {@code application.properties} cuando no hay variables de entorno: lo que obtiene un
 * despliegue nuevo en Render o una ejecución local sin {@code .env}.
 */
class PropiedadesPorOmisionTest {

    private MockEnvironment entorno;

    @BeforeEach
    void cargarPropiedades() throws IOException {
        entorno = new MockEnvironment();
        entorno.getPropertySources().addLast(new ResourcePropertySource("classpath:application.properties"));
    }

    @Test
    void cadaCuentaNuevaAbreConSaldoDe1500() {
        assertThat(entorno.getProperty("onboarding.saldo-inicial")).isEqualTo("1500.00");
    }

    @Test
    void elSaldoInicialSigueSiendoConfigurable() {
        entorno.setProperty("ONBOARDING_SALDO_INICIAL", "0.00");

        assertThat(entorno.getProperty("onboarding.saldo-inicial")).isEqualTo("0.00");
    }

    @Test
    void sinUrlPropiaLasVentasVanAlMismoServidorQueElCatalogo() {
        entorno.setProperty("GESTOPAGO_SERVICE_URL", "http://localhost:8099");

        assertThat(entorno.getProperty("gestopago.transaccion.url")).isEqualTo("http://localhost:8099");
    }

    @Test
    void lasVentasPuedenIrAlSimuladorSinMoverElCatalogo() {
        entorno.setProperty("GESTOPAGO_TRANSACCION_URL", "https://simulador.ejemplo.mx");

        assertThat(entorno.getProperty("gestopago.transaccion.url")).isEqualTo("https://simulador.ejemplo.mx");
        assertThat(entorno.getProperty("gestopago.service.url")).isEqualTo("https://gestopago.portalventas.net");
    }

    @Test
    void elClienteDeVentasUsaLaUrlDeVentas() {
        FeignClient cliente = GestoPagoTransaccionFeignClient.class.getAnnotation(FeignClient.class);

        assertThat(cliente.url()).isEqualTo("${gestopago.transaccion.url}");
    }
}
