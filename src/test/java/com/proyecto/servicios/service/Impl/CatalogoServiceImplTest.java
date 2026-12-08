package com.proyecto.servicios.service.Impl;

import com.proyecto.servicios.config.CatalogoProperties;
import com.proyecto.servicios.enums.GrupoCatalogo;
import com.proyecto.servicios.model.PaginaResponse;
import com.proyecto.servicios.model.gestopago.ConsultaCatalogoRequest;
import com.proyecto.servicios.model.gestopago.DetalleServicioRequest;
import com.proyecto.servicios.model.gestopago.ServicioCatalogoResponse;
import com.proyecto.servicios.repositorys.catalogo.CatalogoProductoRepository;
import com.proyecto.servicios.service.catalogo.AgrupadorCatalogo;
import com.proyecto.servicios.service.exception.CatalogoCacheException;
import com.proyecto.servicios.service.exception.ServicioNoEncontradoException;
import com.proyecto.servicios.soporte.CatalogoPrueba;
import com.proyecto.servicios.soporte.RelojMutable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataAccessResourceFailureException;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static com.proyecto.servicios.soporte.CatalogoPrueba.pagoServicio;
import static com.proyecto.servicios.soporte.CatalogoPrueba.producto;
import static com.proyecto.servicios.soporte.CatalogoPrueba.recarga;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CatalogoServiceImplTest {

    private static final CatalogoProperties PROPIEDADES =
            new CatalogoProperties(CatalogoPrueba.URL_LOGOS, Duration.ofMinutes(10));

    @Mock
    private CatalogoProductoRepository repositorio;

    private final RelojMutable reloj = new RelojMutable(Instant.parse("2026-12-04T18:00:00Z"));
    private CatalogoServiceImpl service;

    @BeforeEach
    void crear() {
        service = new CatalogoServiceImpl(repositorio, new AgrupadorCatalogo(PROPIEDADES), PROPIEDADES, reloj);
    }

    @Test
    void buscaSinImportarAcentosNiMayusculas() {
        when(repositorio.findAll()).thenReturn(List.of(
                pagoServicio(170, "Teléfonos de México", "10.00"),
                recarga(133, 1, "Telcel", "50.00"),
                producto(133, 2, "Telcel", "Paquete Amigo Sin Límite", 1, 1, "100.00", "Número celular")));

        assertThat(servicios(service.consultar(consulta("telefonos", null, null, null, null))))
                .containsExactly("Teléfonos de México");
        assertThat(servicios(service.consultar(consulta("  LÍMITE ", null, null, null, null))))
                .as("también busca en el nombre de cada producto").containsExactly("Telcel");
    }

    @Test
    void filtraPorGrupoYSoloDisponibles() {
        when(repositorio.findAll()).thenReturn(List.of(
                recarga(133, 1, "Telcel", "50.00"),
                pagoServicio(166, "CFE", "12.00"),
                producto(300, 1, "Gas Natural", "Gas Natural", 5, 4, "0.00", "Referencia")));

        assertThat(servicios(service.consultar(consulta(null, GrupoCatalogo.SERVICIOS, null, null, null))))
                .containsExactly("CFE", "Gas Natural");
        assertThat(servicios(service.consultar(consulta(null, GrupoCatalogo.SERVICIOS, true, null, null))))
                .containsExactly("CFE");
        assertThat(servicios(service.consultar(consulta(null, null, true, null, null))))
                .containsExactly("Telcel", "CFE");
    }

    @Test
    void paginaElResultado() {
        when(repositorio.findAll()).thenReturn(List.of(
                pagoServicio(1, "Servicio A", "10.00"), pagoServicio(2, "Servicio B", "10.00"),
                pagoServicio(3, "Servicio C", "10.00"), pagoServicio(4, "Servicio D", "10.00"),
                pagoServicio(5, "Servicio E", "10.00")));

        PaginaResponse<ServicioCatalogoResponse> pagina = service.consultar(consulta(null, null, null, 1, 2));

        assertThat(servicios(pagina)).containsExactly("Servicio C", "Servicio D");
        assertThat(pagina.pagina()).isEqualTo(1);
        assertThat(pagina.tamanio()).isEqualTo(2);
        assertThat(pagina.totalElementos()).isEqualTo(5);
        assertThat(pagina.totalPaginas()).isEqualTo(3);
        assertThat(service.consultar(consulta(null, null, null, 9, 2)).contenido()).isEmpty();
    }

    @Test
    void usaCacheHastaQueVence() {
        when(repositorio.findAll()).thenReturn(List.of(recarga(133, 1, "Telcel", "50.00")));

        service.consultar(consulta(null, null, null, null, null));
        service.detalle(new DetalleServicioRequest(133));
        verify(repositorio, times(1)).findAll();

        reloj.avanzar(Duration.ofMinutes(10).plusSeconds(1));
        service.consultar(consulta(null, null, null, null, null));
        verify(repositorio, times(2)).findAll();

        service.invalidarCache();
        service.consultar(consulta(null, null, null, null, null));
        verify(repositorio, times(3)).findAll();
    }

    @Test
    void detalleInexistenteLanzaServicioNoEncontrado() {
        when(repositorio.findAll()).thenReturn(List.of(recarga(133, 1, "Telcel", "50.00")));

        assertThat(service.detalle(new DetalleServicioRequest(133)).servicio()).isEqualTo("Telcel");
        assertThatThrownBy(() -> service.detalle(new DetalleServicioRequest(999)))
                .isInstanceOf(ServicioNoEncontradoException.class);
    }

    @Test
    void errorDeMongoSeConvierteEnCatalogoCacheException() {
        when(repositorio.findAll()).thenThrow(new DataAccessResourceFailureException("sin conexión"));

        assertThatThrownBy(() -> service.consultar(consulta(null, null, null, null, null)))
                .isInstanceOf(CatalogoCacheException.class);
    }

    private static ConsultaCatalogoRequest consulta(String texto, GrupoCatalogo grupo, Boolean soloDisponibles,
                                                    Integer pagina, Integer tamanio) {
        return new ConsultaCatalogoRequest(texto, grupo, soloDisponibles, pagina, tamanio);
    }

    private static List<String> servicios(PaginaResponse<ServicioCatalogoResponse> pagina) {
        return pagina.contenido().stream().map(ServicioCatalogoResponse::servicio).toList();
    }
}
