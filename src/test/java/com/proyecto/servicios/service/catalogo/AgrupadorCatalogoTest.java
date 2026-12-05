package com.proyecto.servicios.service.catalogo;

import com.proyecto.servicios.config.CatalogoProperties;
import com.proyecto.servicios.enums.DatoPago;
import com.proyecto.servicios.enums.GrupoCatalogo;
import com.proyecto.servicios.model.gestopago.ServicioCatalogoResponse;
import com.proyecto.servicios.soporte.CatalogoPrueba;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;

import static com.proyecto.servicios.soporte.CatalogoPrueba.pagoServicio;
import static com.proyecto.servicios.soporte.CatalogoPrueba.producto;
import static com.proyecto.servicios.soporte.CatalogoPrueba.recarga;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.groups.Tuple.tuple;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

class AgrupadorCatalogoTest {

    private final AgrupadorCatalogo agrupador =
            new AgrupadorCatalogo(new CatalogoProperties(CatalogoPrueba.URL_LOGOS, Duration.ofMinutes(10)));

    @Test
    void agrupaLosProductosDeUnServicio() {
        List<ServicioCatalogoResponse> servicios = agrupador.agrupar(List.of(
                recarga(133, 1, "Telcel", "50.00"),
                recarga(133, 2, "Telcel", "20.00"),
                recarga(133, 3, "Telcel", "100.00")));

        assertThat(servicios).hasSize(1);
        ServicioCatalogoResponse telcel = servicios.get(0);
        assertThat(telcel.idServicio()).isEqualTo(133);
        assertThat(telcel.grupo()).isEqualTo(GrupoCatalogo.RECARGAS);
        assertThat(telcel.grupoNombre()).isEqualTo("Recargas");
        assertThat(telcel.cantidadProductos()).isEqualTo(3);
        assertThat(telcel.montoDesde()).isEqualByComparingTo("20.00");
        assertThat(telcel.comision()).isNull();
        assertThat(telcel.disponible()).isTrue();
        assertThat(telcel.productos()).extracting(p -> p.precio().toPlainString())
                .containsExactly("20.00", "50.00", "100.00");
    }

    @Test
    void pagoDeServicioUsaElPrecioComoComision() {
        ServicioCatalogoResponse cfe = agrupador.agrupar(List.of(pagoServicio(166, "CFE", "12.00"))).get(0);

        assertThat(cfe.montoDesde()).isNull();
        assertThat(cfe.comision()).isEqualByComparingTo("12.00");
        assertThat(cfe.disponible()).isTrue();
        assertThat(cfe.grupo()).isEqualTo(GrupoCatalogo.SERVICIOS);
    }

    @Test
    void tipoFrontCuatroNoEstaDisponible() {
        ServicioCatalogoResponse servicio = agrupador.agrupar(List.of(
                producto(300, 1, "Consulta de saldo", "Consulta", 5, 4, "0.00", "Referencia"))).get(0);

        assertThat(servicio.disponible()).isFalse();
        assertThat(servicio.montoDesde()).isNull();
        assertThat(servicio.comision()).isNull();
    }

    @Test
    void cadaServicioIndicaQueDatoPide() {
        List<ServicioCatalogoResponse> servicios = agrupador.agrupar(List.of(
                producto(133, 1, "Telcel", "Telcel $50", 1, 1, "50.00", "Teléfono"),
                producto(700, 1, "Tarjeta de regalo", "Tarjeta $200", 10, 1, "200.00", ""),
                producto(166, 1, "CFE", "CFE", 5, 2, "12.00", "Número de servicio"),
                producto(300, 1, "Consulta de saldo", "Consulta", 5, 4, "0.00", "Referencia")));

        assertThat(servicios).extracting(ServicioCatalogoResponse::idServicio, ServicioCatalogoResponse::datoPago)
                .containsExactlyInAnyOrder(
                        tuple(133, DatoPago.TELEFONO),
                        tuple(700, DatoPago.NINGUNO),
                        tuple(166, DatoPago.REFERENCIA),
                        tuple(300, DatoPago.NINGUNO));
    }

    @Test
    void urlDelLogoUsaElIdDelServicio() {
        ServicioCatalogoResponse telcel = agrupador.agrupar(List.of(recarga(133, 1, "Telcel", "50.00"))).get(0);

        assertThat(telcel.urlLogo()).startsWith("https://").endsWith("/servicios/133.png");
    }

    @Test
    void idDeTipoDesconocidoCaeEnServicios() {
        List<ServicioCatalogoResponse> servicios = agrupador.agrupar(List.of(
                producto(400, 1, "Nuevo", "Nuevo", 99, 2, "10.00", ""),
                producto(401, 1, "Sin tipo", "Sin tipo", null, 2, "10.00", "")));

        assertThat(servicios).extracting(ServicioCatalogoResponse::grupo)
                .containsOnly(GrupoCatalogo.SERVICIOS);
    }

    @Test
    void descripcionUsaSoloDatosDelCatalogo() {
        ServicioCatalogoResponse cfe = agrupador.agrupar(List.of(pagoServicio(166, "CFE", "12.00"))).get(0);
        ServicioCatalogoResponse sinReferencia = agrupador.agrupar(List.of(
                producto(167, 1, "Agua", "Agua", 5, 2, "8.00", "  "))).get(0);

        assertThat(cfe.descripcion()).contains("Servicios", "comisión", "Número de servicio");
        assertThat(sinReferencia.descripcion()).isNotBlank().doesNotEndWith(":").doesNotEndWith(" ");
    }

    @Test
    void datoACapturarSeMuestraSinEspaciosDosPuntosNiPuntosFinales() {
        ServicioCatalogoResponse servicio = agrupador.agrupar(List.of(
                producto(168, 1, "Gas", "Gas", 5, 2, "8.00", "  Número de contrato : .. "))).get(0);

        assertThat(servicio.descripcion()).endsWith(" Dato a capturar: Número de contrato.");
    }

    @Test
    void textoLargoConPuntuacionInternaSeLimpiaEnTiempoLineal() {
        String referencia = "Referencia" + ":.".repeat(30_000) + "final:";

        ServicioCatalogoResponse servicio = assertTimeoutPreemptively(Duration.ofSeconds(2), () ->
                agrupador.agrupar(List.of(producto(169, 1, "Peaje", "Peaje", 5, 2, "8.00", referencia))).get(0));

        assertThat(servicio.descripcion()).endsWith("final.");
    }

    @Test
    void ordenaPorGrupoYLuegoPorNombreSinAcentos() {
        List<ServicioCatalogoResponse> servicios = agrupador.agrupar(List.of(
                producto(500, 1, "SAT", "SAT", 7, 2, "10.00", "Línea de captura"),
                recarga(133, 1, "Telcel", "50.00"),
                recarga(134, 1, "Átomo Móvil", "50.00"),
                pagoServicio(166, "CFE", "12.00")));

        assertThat(servicios).extracting(ServicioCatalogoResponse::servicio)
                .containsExactly("Átomo Móvil", "Telcel", "CFE", "SAT");
    }
}
