package com.proyecto.servicios.tools;

import com.mongodb.ConnectionString;
import com.mongodb.MongoClientSettings;
import com.mongodb.bulk.BulkWriteResult;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.model.BulkWriteOptions;
import com.mongodb.client.model.ReplaceOneModel;
import com.mongodb.client.model.ReplaceOptions;
import lombok.extern.slf4j.Slf4j;
import org.bson.Document;
import org.bson.types.Decimal128;
import org.bson.types.ObjectId;
import org.springframework.util.StringUtils;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.function.UnaryOperator;

/**
 * Importa el CSV del catálogo de GestoPago en la colección MongoDB usada por la aplicación.
 *
 * <p>El importador es idempotente: hace {@code replaceOne(..., upsert=true)} usando el
 * {@code _id} del CSV. Si un registro no trae {@code _id}, usa el par servicio/producto
 * como clave funcional.</p>
 *
 * <p>Uso desde Gradle:</p>
 * <pre>
 * .\gradlew.bat importCatalogo -Pcsv="C:\ruta\gestopago.catalogo_productos.csv"
 * </pre>
 *
 * <p>Propiedades opcionales: {@code -PmongoUri}, {@code -PmongoDatabase} y
 * {@code -PmongoCollection}. También se pueden definir con las variables de entorno
 * {@code MONGODB_URI}, {@code MONGODB_DATABASE} y {@code MONGODB_COLLECTION}.</p>
 */
@Slf4j
public final class CatalogoCsvImporter {

    static final String DEFAULT_URI = "mongodb://127.0.0.1:27017";
    static final String DEFAULT_DATABASE = "gestopago";
    static final String DEFAULT_COLLECTION = "catalogo_productos";
    static final String CLASE_PRODUCTO = "com.proyecto.servicios.entity.gestopago.CatalogoProducto";

    private static final String ID = "_id";
    private static final String ID_SERVICIO = "idServicio";
    private static final String ID_PRODUCTO = "idProducto";
    private static final List<String> COLUMNAS_OBLIGATORIAS = List.of(
            ID, "servicio", "nombreProducto", ID_SERVICIO, ID_PRODUCTO, "precio", "urlLogo");

    private CatalogoCsvImporter() {
    }

    public static void main(String[] args) throws IOException {
        Configuracion configuracion = Configuracion.resolver(args, System::getProperty, System::getenv);
        List<ReplaceOneModel<Document>> operaciones = construirOperaciones(leerCsv(configuracion.csv()));

        MongoClientSettings settings = MongoClientSettings.builder()
                .applyConnectionString(new ConnectionString(configuracion.uri()))
                .applyToClusterSettings(builder -> builder.serverSelectionTimeout(5, TimeUnit.SECONDS))
                .build();
        try (MongoClient client = MongoClients.create(settings)) {
            MongoCollection<Document> coleccion = client.getDatabase(configuracion.database())
                    .getCollection(configuracion.coleccion());
            escribir(coleccion, operaciones);
        }
    }

    /**
     * Origen del CSV y destino en MongoDB. Cada dato se toma, en orden, de la propiedad del sistema,
     * la variable de entorno, el argumento posicional y el valor por omisión.
     */
    record Configuracion(Path csv, String uri, String database, String coleccion) {

        static Configuracion resolver(String[] args, UnaryOperator<String> propiedades,
                                      UnaryOperator<String> entorno) {
            String csv = primeroConTexto(propiedades.apply("catalogo.csv"), entorno.apply("CATALOGO_CSV"),
                    argumento(args, 0));
            if (csv == null) {
                throw new IllegalArgumentException(
                        "Debe indicar la ruta del CSV con -Pcsv=\"ruta\" o con la variable CATALOGO_CSV");
            }
            String uri = primeroConTexto(propiedades.apply("mongodb.uri"), entorno.apply("MONGODB_URI"),
                    argumento(args, 1), DEFAULT_URI);
            String database = primeroConTexto(propiedades.apply("mongodb.database"),
                    entorno.apply("MONGODB_DATABASE"), argumento(args, 2),
                    new ConnectionString(uri).getDatabase(), DEFAULT_DATABASE);
            String coleccion = primeroConTexto(propiedades.apply("mongodb.collection"),
                    entorno.apply("MONGODB_COLLECTION"), argumento(args, 3), DEFAULT_COLLECTION);
            return new Configuracion(Path.of(csv), uri, database, coleccion);
        }

        private static String argumento(String[] args, int posicion) {
            return args.length > posicion ? args[posicion] : null;
        }
    }

    static String leerCsv(Path archivo) throws IOException {
        if (!Files.isRegularFile(archivo)) {
            throw new IllegalArgumentException("No existe el archivo CSV: " + archivo.toAbsolutePath());
        }
        return Files.readString(archivo, StandardCharsets.UTF_8);
    }

    /** Convierte el contenido del CSV en reemplazos con upsert, uno por producto. */
    static List<ReplaceOneModel<Document>> construirOperaciones(String contenido) {
        List<List<String>> filas = parseCsv(contenido);
        if (filas.isEmpty()) {
            throw new IllegalArgumentException("El CSV está vacío");
        }
        Map<String, Integer> columnas = indexarColumnas(filas.get(0));
        validarColumnas(columnas);

        List<ReplaceOneModel<Document>> operaciones = new ArrayList<>();
        for (List<String> fila : filas.subList(1, filas.size())) {
            Document documento = crearDocumento(fila, columnas);
            operaciones.add(new ReplaceOneModel<>(filtro(documento, columnas, fila), documento,
                    new ReplaceOptions().upsert(true)));
        }
        if (operaciones.isEmpty()) {
            throw new IllegalArgumentException("El CSV no contiene registros de productos");
        }
        return operaciones;
    }

    /** Aplica los reemplazos sin orden (un error no detiene el resto) y registra el resultado. */
    static BulkWriteResult escribir(MongoCollection<Document> coleccion, List<ReplaceOneModel<Document>> operaciones) {
        BulkWriteResult resultado = coleccion.bulkWrite(operaciones, new BulkWriteOptions().ordered(false));
        log.info("CSV procesado: {} productos. Insertados: {}, reemplazados: {}, coincidencias: {}",
                operaciones.size(), resultado.getUpserts().size(), resultado.getModifiedCount(),
                resultado.getMatchedCount());
        log.info("La colección {} tiene {} documentos en total",
                coleccion.getNamespace().getFullName(), coleccion.countDocuments());
        return resultado;
    }

    private static Document crearDocumento(List<String> fila, Map<String, Integer> columnas) {
        Document documento = new Document();

        String id = valor(fila, columnas, ID);
        if (StringUtils.hasText(id)) {
            documento.put(ID, ObjectId.isValid(id) ? new ObjectId(id) : id);
        }

        ponerTexto(documento, "servicio", valor(fila, columnas, "servicio"));
        ponerTexto(documento, "nombreProducto", valor(fila, columnas, "nombreProducto"));
        ponerEntero(documento, ID_SERVICIO, valor(fila, columnas, ID_SERVICIO));
        ponerEntero(documento, ID_PRODUCTO, valor(fila, columnas, ID_PRODUCTO));
        ponerEntero(documento, "idCatTipoServicio", valor(fila, columnas, "idCatTipoServicio"));
        ponerEntero(documento, "tipoFront", valor(fila, columnas, "tipoFront"));
        ponerBooleano(documento, "hasDigitoVerificador", valor(fila, columnas, "hasDigitoVerificador"));
        ponerDecimal(documento, "precio", valor(fila, columnas, "precio"));
        ponerBooleano(documento, "showAyuda", valor(fila, columnas, "showAyuda"));
        ponerTexto(documento, "tipoReferencia", valor(fila, columnas, "tipoReferencia"));
        ponerTexto(documento, "legend", valor(fila, columnas, "legend"));
        ponerTexto(documento, "urlLogo", valor(fila, columnas, "urlLogo"));

        String clase = valor(fila, columnas, "_class");
        documento.put("_class", StringUtils.hasText(clase) ? clase : CLASE_PRODUCTO);
        return documento;
    }

    private static Document filtro(Document documento, Map<String, Integer> columnas, List<String> fila) {
        if (documento.containsKey(ID)) {
            return new Document(ID, documento.get(ID));
        }
        return new Document(ID_SERVICIO, parseEntero(valor(fila, columnas, ID_SERVICIO)))
                .append(ID_PRODUCTO, parseEntero(valor(fila, columnas, ID_PRODUCTO)));
    }

    private static void validarColumnas(Map<String, Integer> columnas) {
        COLUMNAS_OBLIGATORIAS.stream()
                .filter(requerida -> !columnas.containsKey(requerida))
                .findFirst()
                .ifPresent(faltante -> {
                    throw new IllegalArgumentException("Falta la columna obligatoria en el CSV: " + faltante);
                });
    }

    private static Map<String, Integer> indexarColumnas(List<String> encabezado) {
        Map<String, Integer> columnas = new HashMap<>();
        for (int i = 0; i < encabezado.size(); i++) {
            columnas.put(encabezado.get(i).replace("\uFEFF", "").trim(), i);
        }
        return columnas;
    }

    private static String valor(List<String> fila, Map<String, Integer> columnas, String columna) {
        Integer indice = columnas.get(columna);
        return indice == null || indice >= fila.size() ? null : fila.get(indice);
    }

    private static void ponerTexto(Document documento, String campo, String valor) {
        if (StringUtils.hasText(valor)) {
            documento.put(campo, valor);
        }
    }

    private static void ponerEntero(Document documento, String campo, String valor) {
        Integer numero = parseEntero(valor);
        if (numero != null) {
            documento.put(campo, numero);
        }
    }

    private static Integer parseEntero(String valor) {
        if (!StringUtils.hasText(valor)) {
            return null;
        }
        try {
            return Integer.valueOf(valor.trim());
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("Valor entero inválido en el CSV: " + valor, exception);
        }
    }

    private static void ponerBooleano(Document documento, String campo, String valor) {
        if (StringUtils.hasText(valor)) {
            documento.put(campo, Boolean.parseBoolean(valor.trim()));
        }
    }

    private static void ponerDecimal(Document documento, String campo, String valor) {
        if (!StringUtils.hasText(valor)) {
            return;
        }
        try {
            documento.put(campo, new Decimal128(new BigDecimal(valor.trim())));
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("Precio inválido en el CSV: " + valor, exception);
        }
    }

    /**
     * Parser CSV mínimo compatible con RFC 4180: soporta campos entre comillas, comas
     * internas, comillas escapadas ("") y saltos de línea dentro de un campo. Omite las filas vacías.
     */
    static List<List<String>> parseCsv(String contenido) {
        LectorCsv lector = new LectorCsv();
        for (int i = 0; i < contenido.length(); i++) {
            char caracter = contenido.charAt(i);
            boolean comillaEscapada = caracter == '"' && i + 1 < contenido.length() && contenido.charAt(i + 1) == '"';
            if (lector.leer(caracter, comillaEscapada)) {
                i++;
            }
        }
        return lector.terminar();
    }

    /** Estado del parser: separa el recorrido del texto de la decisión por carácter. */
    private static final class LectorCsv {
        private final List<List<String>> filas = new ArrayList<>();
        private List<String> fila = new ArrayList<>();
        private final StringBuilder campo = new StringBuilder();
        private boolean entreComillas;

        /** @return {@code true} si consumió también el carácter siguiente (comilla escapada) */
        boolean leer(char caracter, boolean comillaEscapada) {
            if (entreComillas) {
                return leerEntreComillas(caracter, comillaEscapada);
            }
            switch (caracter) {
                case '"' -> entreComillas = true;
                case ',' -> cerrarCampo();
                case '\n' -> cerrarFila();
                case '\r' -> { /* los fines de línea CRLF se tratan como LF */ }
                default -> campo.append(caracter);
            }
            return false;
        }

        private boolean leerEntreComillas(char caracter, boolean comillaEscapada) {
            if (caracter != '"') {
                campo.append(caracter);
                return false;
            }
            if (comillaEscapada) {
                campo.append('"');
                return true;
            }
            entreComillas = false;
            return false;
        }

        private void cerrarCampo() {
            fila.add(campo.toString());
            campo.setLength(0);
        }

        private void cerrarFila() {
            cerrarCampo();
            filas.add(fila);
            fila = new ArrayList<>();
        }

        List<List<String>> terminar() {
            if (!campo.isEmpty() || !fila.isEmpty()) {
                cerrarFila();
            }
            filas.removeIf(registro -> registro.size() == 1 && !StringUtils.hasText(registro.get(0)));
            return filas;
        }
    }

    private static String primeroConTexto(String... valores) {
        for (String valor : valores) {
            if (StringUtils.hasText(valor)) {
                return valor.trim();
            }
        }
        return null;
    }
}
