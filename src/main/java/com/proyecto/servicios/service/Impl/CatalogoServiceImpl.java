package com.proyecto.servicios.service.Impl;

import com.proyecto.servicios.config.CatalogoProperties;
import com.proyecto.servicios.entity.gestopago.CatalogoProducto;
import com.proyecto.servicios.model.PaginaResponse;
import com.proyecto.servicios.model.gestopago.ConsultaCatalogoRequest;
import com.proyecto.servicios.model.gestopago.DetalleServicioRequest;
import com.proyecto.servicios.model.gestopago.ProductoCatalogoResponse;
import com.proyecto.servicios.model.gestopago.ServicioCatalogoResponse;
import com.proyecto.servicios.repositorys.catalogo.CatalogoProductoRepository;
import com.proyecto.servicios.service.CatalogoService;
import com.proyecto.servicios.service.catalogo.AgrupadorCatalogo;
import com.proyecto.servicios.service.exception.CatalogoCacheException;
import com.proyecto.servicios.service.exception.ServicioNoEncontradoException;
import com.proyecto.servicios.tools.NormalizadorTexto;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import java.util.stream.Stream;

/**
 * Guarda en memoria el catálogo agrupado durante {@code gestopago.catalogo.vigencia-cache}, para no leer
 * MongoDB en cada consulta. Sincronizar con GestoPago invalida la caché.
 */
@Slf4j
@Service
public class CatalogoServiceImpl implements CatalogoService {

    private final CatalogoProductoRepository repositorio;
    private final AgrupadorCatalogo agrupador;
    private final CatalogoProperties propiedades;
    private final Clock clock;
    private final AtomicReference<CacheCatalogo> cache = new AtomicReference<>(CacheCatalogo.vencida());

    public CatalogoServiceImpl(CatalogoProductoRepository repositorio,
                               AgrupadorCatalogo agrupador,
                               CatalogoProperties propiedades,
                               Clock clock) {
        this.repositorio = repositorio;
        this.agrupador = agrupador;
        this.propiedades = propiedades;
        this.clock = clock;
    }

    @Override
    public PaginaResponse<ServicioCatalogoResponse> consultar(ConsultaCatalogoRequest consulta) {
        String texto = NormalizadorTexto.nombre(consulta.texto());
        List<ServicioCatalogoResponse> encontrados = entradas().stream()
                .filter(entrada -> consulta.grupo() == null || entrada.servicio().grupo() == consulta.grupo())
                .filter(entrada -> !Boolean.TRUE.equals(consulta.soloDisponibles()) || entrada.servicio().disponible())
                .filter(entrada -> texto == null || entrada.contiene(texto))
                .map(EntradaCatalogo::servicio)
                .toList();
        Pageable paginacion = consulta.paginacion(Sort.unsorted());
        int desde = (int) Math.min(paginacion.getOffset(), encontrados.size());
        int hasta = Math.min(desde + paginacion.getPageSize(), encontrados.size());
        return PaginaResponse.de(new PageImpl<>(encontrados.subList(desde, hasta), paginacion, encontrados.size()),
                Function.identity());
    }

    @Override
    public ServicioCatalogoResponse detalle(DetalleServicioRequest request) {
        return entradas().stream()
                .map(EntradaCatalogo::servicio)
                .filter(servicio -> servicio.idServicio().equals(request.idServicio()))
                .findFirst()
                .orElseThrow(() -> new ServicioNoEncontradoException(request.idServicio()));
    }

    @Override
    public void invalidarCache() {
        cache.set(CacheCatalogo.vencida());
        log.info("Caché en memoria del catálogo invalidada");
    }

    /**
     * Si la caché se invalida mientras se lee MongoDB, lo leído responde esta consulta pero no se guarda:
     * podría ser anterior a la sincronización.
     */
    private List<EntradaCatalogo> entradas() {
        CacheCatalogo actual = cache.get();
        Instant ahora = clock.instant();
        if (actual.vigente(ahora, propiedades.vigenciaCache())) {
            return actual.entradas();
        }
        CacheCatalogo nueva = new CacheCatalogo(cargar(), ahora);
        cache.compareAndSet(actual, nueva);
        return nueva.entradas();
    }

    private List<EntradaCatalogo> cargar() {
        List<CatalogoProducto> productos;
        try {
            productos = repositorio.findAll();
        } catch (DataAccessException exception) {
            log.error("No fue posible leer el catálogo desde MongoDB ({})", exception.getClass().getSimpleName());
            throw new CatalogoCacheException("No fue posible leer el catálogo desde MongoDB", exception);
        }
        List<EntradaCatalogo> entradas = agrupador.agrupar(productos).stream().map(EntradaCatalogo::de).toList();
        log.info("Catálogo leído de MongoDB: {} servicios de {} productos", entradas.size(), productos.size());
        return entradas;
    }

    private record CacheCatalogo(List<EntradaCatalogo> entradas, Instant cargadoEn) {

        static CacheCatalogo vencida() {
            return new CacheCatalogo(List.of(), Instant.MIN);
        }

        boolean vigente(Instant ahora, Duration vigencia) {
            return ahora.isBefore(cargadoEn.plus(vigencia));
        }
    }

    /** Servicio con sus nombres ya normalizados para buscar sin repetir la normalización. */
    private record EntradaCatalogo(ServicioCatalogoResponse servicio, List<String> textos) {

        static EntradaCatalogo de(ServicioCatalogoResponse servicio) {
            List<String> textos = Stream.concat(Stream.of(servicio.servicio()),
                            servicio.productos().stream().map(ProductoCatalogoResponse::nombreProducto))
                    .map(NormalizadorTexto::nombre)
                    .filter(Objects::nonNull)
                    .toList();
            return new EntradaCatalogo(servicio, textos);
        }

        boolean contiene(String texto) {
            return textos.stream().anyMatch(nombre -> nombre.contains(texto));
        }
    }
}
