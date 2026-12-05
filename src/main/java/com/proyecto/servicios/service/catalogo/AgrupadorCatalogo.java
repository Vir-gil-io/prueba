package com.proyecto.servicios.service.catalogo;

import com.proyecto.servicios.config.CatalogoProperties;
import com.proyecto.servicios.entity.gestopago.CatalogoProducto;
import com.proyecto.servicios.enums.DatoPago;
import com.proyecto.servicios.enums.GrupoCatalogo;
import com.proyecto.servicios.model.gestopago.ProductoCatalogoResponse;
import com.proyecto.servicios.model.gestopago.ServicioCatalogoResponse;
import com.proyecto.servicios.tools.NormalizadorTexto;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Convierte los productos del catálogo de GestoPago (uno por monto o por servicio) en servicios con sus
 * productos, que es como los presentan la web y la app.
 */
@Component
public class AgrupadorCatalogo {

    static final int TIPO_FRONT_MONTO_FIJO = 1;
    static final int TIPO_FRONT_PAGO_SERVICIO = 2;

    private static final String MARCADOR_ID = "{idServicio}";

    /** {@code <br>}, {@code <br/>} o la secuencia de texto "\n"; sin cuantificadores anidados. */
    private static final Pattern SALTOS_HTML = Pattern.compile("<br\\s*/?>|\\\\n", Pattern.CASE_INSENSITIVE);

    private static final Comparator<CatalogoProducto> POR_PRECIO = Comparator
            .comparing(CatalogoProducto::getPrecio, Comparator.nullsLast(Comparator.naturalOrder()))
            .thenComparing(CatalogoProducto::getIdProducto, Comparator.nullsLast(Comparator.naturalOrder()));

    private static final Comparator<ServicioCatalogoResponse> POR_GRUPO_Y_NOMBRE = Comparator
            .comparing(ServicioCatalogoResponse::grupo)
            .thenComparing(servicio -> Objects.requireNonNullElse(NormalizadorTexto.nombre(servicio.servicio()), ""))
            .thenComparing(ServicioCatalogoResponse::idServicio);

    private final CatalogoProperties propiedades;

    public AgrupadorCatalogo(CatalogoProperties propiedades) {
        this.propiedades = propiedades;
    }

    /** Un servicio por {@code idServicio}, ordenados por grupo y luego por nombre sin acentos. */
    public List<ServicioCatalogoResponse> agrupar(List<CatalogoProducto> productos) {
        Map<Integer, List<CatalogoProducto>> porServicio = productos.stream()
                .filter(producto -> producto.getIdServicio() != null)
                .collect(Collectors.groupingBy(CatalogoProducto::getIdServicio, LinkedHashMap::new,
                        Collectors.toList()));
        return porServicio.entrySet().stream()
                .map(entrada -> servicio(entrada.getKey(), entrada.getValue()))
                .sorted(POR_GRUPO_Y_NOMBRE)
                .toList();
    }

    private ServicioCatalogoResponse servicio(Integer idServicio, List<CatalogoProducto> productos) {
        List<CatalogoProducto> ordenados = productos.stream().sorted(POR_PRECIO).toList();
        CatalogoProducto primero = ordenados.get(0);
        GrupoCatalogo grupo = GrupoCatalogo.de(primero.getIdCatTipoServicio());
        Integer tipoFront = primero.getTipoFront();
        boolean montoFijo = Objects.equals(tipoFront, TIPO_FRONT_MONTO_FIJO);
        boolean pagoServicio = Objects.equals(tipoFront, TIPO_FRONT_PAGO_SERVICIO);
        String tipoReferencia = primerTexto(ordenados, CatalogoProducto::getTipoReferencia);
        DatoPago datoPago = DatoPago.de(tipoFront, primero.getIdCatTipoServicio());
        BigDecimal precioPrimero = primero.getPrecio();
        return new ServicioCatalogoResponse(
                idServicio,
                primerTexto(ordenados, CatalogoProducto::getServicio),
                grupo,
                grupo.nombre(),
                propiedades.urlLogos().replace(MARCADOR_ID, String.valueOf(idServicio)),
                tipoFront,
                tipoReferencia,
                datoPago,
                primerTexto(ordenados, producto -> sinSaltosHtml(producto.getLegend())),
                descripcion(grupo, montoFijo, pagoServicio, ordenados.size(), datoPago),
                montoFijo || pagoServicio,
                montoFijo ? precioPrimero : null,
                pagoServicio ? precioPrimero : null,
                ordenados.size(),
                ordenados.stream()
                        .map(producto -> new ProductoCatalogoResponse(producto.getIdProducto(),
                                producto.getNombreProducto(), producto.getPrecio()))
                        .toList());
    }

    /**
     * Solo datos del catálogo: grupo, forma de pago y el dato que se captura. El dato sale de {@link DatoPago}:
     * {@code tipoReferencia} trae códigos del proveedor ("a", "b", "bc") que no le dicen nada al cliente.
     */
    private static String descripcion(GrupoCatalogo grupo, boolean montoFijo, boolean pagoServicio,
                                      int cantidadProductos, DatoPago datoPago) {
        StringBuilder texto = new StringBuilder(grupo.nombre()).append(". ");
        if (montoFijo) {
            texto.append(cantidadProductos == 1 ? "Monto fijo." : "Montos fijos.");
        } else if (pagoServicio) {
            texto.append("Pago de servicio con comisión.");
        } else {
            return texto.append("No disponible por ahora.").toString();
        }
        return texto.append(switch (datoPago) {
            case TELEFONO -> " Necesitas el número celular a 10 dígitos.";
            case REFERENCIA -> " Necesitas la referencia de tu recibo.";
            case NINGUNO -> " Recibes tu código en el comprobante.";
        }).toString();
    }

    /**
     * Algunas leyendas del proveedor traen saltos de línea en HTML ({@code <br>}) o la secuencia "\n"
     * escrita como texto. Se cambian por espacios: la web y la app muestran texto plano, nunca HTML.
     */
    private static String sinSaltosHtml(String leyenda) {
        return leyenda == null ? null : SALTOS_HTML.matcher(leyenda).replaceAll(" ");
    }

    /** Primer valor con texto entre los productos, sin espacios ni puntuación final. */
    private static String primerTexto(List<CatalogoProducto> productos, Function<CatalogoProducto, String> campo) {
        return productos.stream()
                .map(campo)
                .map(NormalizadorTexto::texto)
                .filter(Objects::nonNull)
                .map(AgrupadorCatalogo::sinPuntuacionFinal)
                .filter(valor -> !valor.isEmpty())
                .findFirst()
                .orElse(null);
    }

    /** Quita espacios, dos puntos y puntos del final. Recorre desde el final: tiempo lineal con cualquier texto. */
    private static String sinPuntuacionFinal(String valor) {
        int fin = valor.length();
        while (fin > 0 && esPuntuacionFinal(valor.charAt(fin - 1))) {
            fin--;
        }
        return valor.substring(0, fin);
    }

    private static boolean esPuntuacionFinal(char caracter) {
        return Character.isWhitespace(caracter) || caracter == ':' || caracter == '.';
    }
}
