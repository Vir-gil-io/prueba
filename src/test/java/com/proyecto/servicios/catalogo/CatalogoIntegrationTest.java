package com.proyecto.servicios.catalogo;

import com.proyecto.servicios.service.CatalogoService;
import com.proyecto.servicios.soporte.PruebaIntegracion;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.List;

import static com.proyecto.servicios.soporte.CatalogoPrueba.pagoServicio;
import static com.proyecto.servicios.soporte.CatalogoPrueba.recarga;
import static org.hamcrest.Matchers.matchesPattern;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Catálogo para el front sobre la aplicación completa; MongoDB se simula con el repositorio. */
class CatalogoIntegrationTest extends PruebaIntegracion {

    @Autowired
    private CatalogoService catalogoService;

    @BeforeEach
    void catalogo() {
        when(catalogoProductoRepository.findAll()).thenReturn(List.of(
                recarga(133, 1, "Telcel", "50.00"),
                recarga(133, 2, "Telcel", "100.00"),
                pagoServicio(166, "CFE", "12.00")));
        catalogoService.invalidarCache();
    }

    @Test
    void consultaEsPublicaYDevuelveServiciosConLogo() throws Exception {
        mvc.perform(cuerpo(post("/productos/consulta"), "{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.codigo").value(0))
                .andExpect(jsonPath("$.datos.totalElementos").value(2))
                .andExpect(jsonPath("$.datos.contenido[0].servicio").value("Telcel"))
                .andExpect(jsonPath("$.datos.contenido[0].cantidadProductos").value(2))
                .andExpect(jsonPath("$.datos.contenido[0].urlLogo")
                        .value(matchesPattern("^https://.+/servicios/133\\.png$")));
    }

    @Test
    void detalleDevuelveLosProductosDelServicio() throws Exception {
        mvc.perform(cuerpo(post("/productos/detalle"), "{\"idServicio\": 133}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.datos.productos.length()").value(2))
                .andExpect(jsonPath("$.datos.grupo").value("RECARGAS"));
    }

    @Test
    void detalleInexistenteResponde404() throws Exception {
        mvc.perform(cuerpo(post("/productos/detalle"), "{\"idServicio\": 999}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.tipo").value("SERVICIO_NO_ENCONTRADO"));
    }

    @Test
    void consultaRechazaTamanioMayorA50() throws Exception {
        mvc.perform(cuerpo(post("/productos/consulta"), "{\"tamanio\": 51}"))
                .andExpect(status().isBadRequest());
    }
}
