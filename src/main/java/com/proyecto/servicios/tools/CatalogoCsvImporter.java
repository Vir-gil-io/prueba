package com.proyecto.servicios.tools;

import com.mongodb.ConnectionString;
import com.mongodb.MongoClientSettings;
import com.mongodb.bulk.BulkWriteResult;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.model.BulkWriteOptions;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.ReplaceOneModel;
import com.mongodb.client.model.ReplaceOptions;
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
public final class CatalogoCsvImporter {

    private static final String DEFAULT_URI = "mongodb://127.0.0.1:27017";
    private static final String DEFAULT_DATABASE = "gestopago";
    private static final String DEFAULT_COLLECTION = "catalogo_productos";
    private static final String CLASE_PRODUCTO = "com.proyecto.servicios.entity.gestopago.CatalogoProducto";

    private CatalogoCsvImporter() {
    }

    public static void main(String[] args) throws IOException {
        String csvPath = firstNonBlank(
                System.getProperty("catalogo.csv"),
                System.getenv("CATALOGO_CSV"),
                args.length > 0 ? args[0] : null);
        if (!StringUtils.hasText(csvPath)) {
            throw new IllegalArgumentException(
                    "Debe indicar la ruta del CSV con -Pcsv=\"ruta\" o con la variable CATALOGO_CSV");
        }

        String uri = firstNonBlank(
                System.getProperty("mongodb.uri"),
                System.getenv("MONGODB_URI"),
                args.length > 1 ? args[1] : null,
                DEFAULT_URI);
        String database = firstNonBlank(
                System.getProperty("mongodb.database"),
                System.getenv("MONGODB_DATABASE"),
                args.length > 2 ? args[2] : null,
                databaseFromUri(uri),
                DEFAULT_DATABASE);
        String collectionName = firstNonBlank(
                System.getProperty("mongodb.collection"),
                System.getenv("MONGODB_COLLECTION"),
                args.length > 3 ? args[3] : null,
                DEFAULT_COLLECTION);

        Path archivo = Path.of(csvPath);
        if (!Files.isRegularFile(archivo)) {
            throw new IllegalArgumentException("No existe el archivo CSV: " + archivo.toAbsolutePath());
        }

        List<List<String>> filas = parseCsv(Files.readString(archivo, StandardCharsets.UTF_8));
        if (filas.isEmpty()) {
            throw new IllegalArgumentException("El CSV está vacío: " + archivo.toAbsolutePath());
        }

        Map<String, Integer> columnas = indexarColumnas(filas.get(0));
        validarColumnas(columnas);

        MongoClientSettings settings = MongoClientSettings.builder()
                .applyConnectionString(new ConnectionString(uri))
                .applyToClusterSettings(builder -> builder.serverSelectionTimeout(5, TimeUnit.SECONDS))
                .build();

        try (MongoClient client = MongoClients.create(settings)) {
            MongoCollection<Document> coleccion = client.getDatabase(database).getCollection(collectionName);
            List<ReplaceOneModel<Document>> operaciones = new ArrayList<>();

            for (int i = 1; i < filas.size(); i++) {
                List<String> fila = filas.get(i);
                if (fila.isEmpty() || (fila.size() == 1 && !StringUtils.hasText(fila.get(0)))) {
                    continue;
                }

                Document documento = crearDocumento(fila, columnas);
                Document filtro = filtro(documento, columnas, fila);
                operaciones.add(new ReplaceOneModel<>(filtro, documento,
                        new ReplaceOptions().upsert(true)));
            }

            if (operaciones.isEmpty()) {
                throw new IllegalArgumentException("El CSV no contiene registros de productos");
            }

            BulkWriteResult resultado = coleccion.bulkWrite(
                    operaciones, new BulkWriteOptions().ordered(false));

            long total = coleccion.countDocuments();
            System.out.printf("CSV procesado: %d registros (%d archivos)%n",
                    operaciones.size(), filas.size() - 1);
            System.out.printf("MongoDB %s.%s: %d documentos en total%n", database, collectionName, total);
            System.out.printf("Insertados: %d, reemplazados: %d, coincidencias: %d%n",
                    resultado.getUpserts().size(), resultado.getModifiedCount(), resultado.getMatchedCount());
            System.out.println("Muestra de documentos importados:");
            coleccion.find().limit(2).forEach(documento -> System.out.println("  " + documento.toJson()));
        }
    }

    private static Document crearDocumento(List<String> fila, Map<String, Integer> columnas) {
        Document documento = new Document();

        String id = valor(fila, columnas, "_id");
        if (StringUtils.hasText(id)) {
            documento.put("_id", ObjectId.isValid(id) && id.length() == 24 ? new ObjectId(id) : id);
        }

        ponerTexto(documento, "servicio", valor(fila, columnas, "servicio"));
        ponerTexto(documento, "nombreProducto", valor(fila, columnas, "nombreProducto"));
        ponerEntero(documento, "idServicio", valor(fila, columnas, "idServicio"));
        ponerEntero(documento, "idProducto", valor(fila, columnas, "idProducto"));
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
        if (documento.containsKey("_id")) {
            return new Document("_id", documento.get("_id"));
        }
        String idServicio = valor(fila, columnas, "idServicio");
        String idProducto = valor(fila, columnas, "idProducto");
        return new Document("idServicio", parseEntero(idServicio))
                .append("idProducto", parseEntero(idProducto));
    }

    private static void validarColumnas(Map<String, Integer> columnas) {
        for (String requerida : List.of("_id", "servicio", "nombreProducto", "idServicio",
                "idProducto", "precio", "urlLogo")) {
            if (!columnas.containsKey(requerida)) {
                throw new IllegalArgumentException("Falta la columna obligatoria en el CSV: " + requerida);
            }
        }
    }

    private static Map<String, Integer> indexarColumnas(List<String> encabezado) {
        Map<String, Integer> columnas = new HashMap<>();
        for (int i = 0; i < encabezado.size(); i++) {
            String nombre = encabezado.get(i).replace("\uFEFF", "").trim();
            columnas.put(nombre, i);
        }
        return columnas;
    }

    private static String valor(List<String> fila, Map<String, Integer> columnas, String columna) {
        Integer indice = columnas.get(columna);
        if (indice == null || indice >= fila.size()) {
            return null;
        }
        return fila.get(indice);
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
     * internas, comillas escapadas ("") y saltos de línea dentro de un campo.
     */
    static List<List<String>> parseCsv(String contenido) {
        List<List<String>> filas = new ArrayList<>();
        List<String> fila = new ArrayList<>();
        StringBuilder campo = new StringBuilder();
        boolean entreComillas = false;

        for (int i = 0; i < contenido.length(); i++) {
            char caracter = contenido.charAt(i);
            if (entreComillas) {
                if (caracter == '"') {
                    if (i + 1 < contenido.length() && contenido.charAt(i + 1) == '"') {
                        campo.append('"');
                        i++;
                    } else {
                        entreComillas = false;
                    }
                } else {
                    campo.append(caracter);
                }
            } else if (caracter == '"') {
                entreComillas = true;
            } else if (caracter == ',') {
                fila.add(campo.toString());
                campo.setLength(0);
            } else if (caracter == '\n') {
                fila.add(campo.toString());
                filas.add(fila);
                fila = new ArrayList<>();
                campo.setLength(0);
            } else if (caracter != '\r') {
                campo.append(caracter);
            }
        }

        if (campo.length() > 0 || !fila.isEmpty()) {
            fila.add(campo.toString());
            filas.add(fila);
        }
        filas.removeIf(registro -> registro.size() == 1 && !StringUtils.hasText(registro.get(0)));
        return filas;
    }

    private static String databaseFromUri(String uri) {
        String database = new ConnectionString(uri).getDatabase();
        return StringUtils.hasText(database) ? database : null;
    }

    private static String firstNonBlank(String... valores) {
        for (String valor : valores) {
            if (StringUtils.hasText(valor)) {
                return valor.trim();
            }
        }
        return null;
    }
}
