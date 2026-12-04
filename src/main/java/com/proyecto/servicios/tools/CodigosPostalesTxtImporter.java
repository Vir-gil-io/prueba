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
import org.springframework.util.StringUtils;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import java.util.function.ToIntFunction;
import java.util.function.UnaryOperator;
import java.util.regex.Pattern;

/**
 * Importa el catálogo de códigos postales de SEPOMEX (archivo TXT separado por "|", en ISO-8859-1) a
 * MongoDB: un documento por código postal con sus asentamientos. Es idempotente: reemplaza con upsert
 * por {@code _id} (el código postal).
 *
 * <p>Uso desde Gradle:</p>
 * <pre>
 * .\gradlew.bat importCodigosPostales -Ptxt="C:\ruta\CPdescarga.txt"
 * </pre>
 *
 * <p>Opcionales: {@code -PmongoUri}, {@code -PmongoDatabase} y {@code -PcodigosColeccion} (o las variables
 * {@code MONGODB_URI}, {@code MONGODB_DATABASE} y {@code CODIGOS_POSTALES_COLECCION}). No se usa
 * {@code MONGODB_COLLECTION} para no escribir por error en la colección del catálogo de productos.</p>
 */
@Slf4j
public final class CodigosPostalesTxtImporter {

    static final String DEFAULT_URI = "mongodb://127.0.0.1:27017";
    static final String DEFAULT_DATABASE = "gestopago";
    static final String DEFAULT_COLLECTION = "codigos_postales";

    private static final String CODIGO = "d_codigo";
    private static final String ASENTAMIENTO = "d_asenta";
    private static final String TIPO_ASENTAMIENTO = "d_tipo_asenta";
    private static final String MUNICIPIO = "D_mnpio";
    private static final String ESTADO = "d_estado";
    private static final String CIUDAD = "d_ciudad";
    private static final String ZONA = "d_zona";
    private static final List<String> COLUMNAS = List.of(
            CODIGO, ASENTAMIENTO, TIPO_ASENTAMIENTO, MUNICIPIO, ESTADO, CIUDAD, ZONA);
    private static final Pattern FIN_DE_LINEA = Pattern.compile("\\r?\\n");
    private static final Pattern SEPARADOR = Pattern.compile("\\|");
    private static final Pattern CINCO_DIGITOS = Pattern.compile("\\d{5}");
    private static final String ASENTAMIENTOS = "asentamientos";
    private static final String NOMBRE = "nombre";

    private CodigosPostalesTxtImporter() {
    }

    public static void main(String[] args) throws IOException {
        Configuracion configuracion = Configuracion.resolver(args, System::getProperty, System::getenv);
        List<Document> documentos = agrupar(leerArchivo(configuracion.txt()));
        Longitudes longitudes = longitudesMaximas(documentos);
        List<ReplaceOneModel<Document>> operaciones = documentos.stream()
                .map(documento -> new ReplaceOneModel<>(new Document("_id", documento.get("_id")), documento,
                        new ReplaceOptions().upsert(true)))
                .toList();

        MongoClientSettings settings = MongoClientSettings.builder()
                .applyConnectionString(new ConnectionString(configuracion.uri()))
                .applyToClusterSettings(builder -> builder.serverSelectionTimeout(5, TimeUnit.SECONDS))
                .build();
        try (MongoClient client = MongoClients.create(settings)) {
            MongoCollection<Document> coleccion = client.getDatabase(configuracion.database())
                    .getCollection(configuracion.coleccion());
            BulkWriteResult resultado = coleccion.bulkWrite(operaciones, new BulkWriteOptions().ordered(false));
            log.info("TXT procesado: {} códigos postales. Insertados: {}, reemplazados: {}",
                    operaciones.size(), resultado.getUpserts().size(), resultado.getModifiedCount());
            log.info("Longitud máxima: asentamiento {} y municipio {} caracteres",
                    longitudes.asentamiento(), longitudes.municipio());
            log.info("La colección {} tiene {} documentos en total",
                    coleccion.getNamespace().getFullName(), coleccion.countDocuments());
        }
    }

    /**
     * Origen del TXT y destino en MongoDB. Cada dato se toma, en orden, de la propiedad del sistema, la
     * variable de entorno, el argumento posicional y el valor por omisión.
     */
    record Configuracion(Path txt, String uri, String database, String coleccion) {

        static Configuracion resolver(String[] args, UnaryOperator<String> propiedades,
                                      UnaryOperator<String> entorno) {
            String txt = primeroConTexto(propiedades.apply("codigos.txt"), entorno.apply("SEPOMEX_TXT"),
                    argumento(args, 0));
            if (txt == null) {
                throw new IllegalArgumentException(
                        "Debe indicar la ruta del TXT de SEPOMEX con -Ptxt=\"ruta\" o con la variable SEPOMEX_TXT");
            }
            String uri = primeroConTexto(propiedades.apply("mongodb.uri"), entorno.apply("MONGODB_URI"),
                    argumento(args, 1), DEFAULT_URI);
            String database = primeroConTexto(propiedades.apply("mongodb.database"),
                    entorno.apply("MONGODB_DATABASE"), argumento(args, 2),
                    new ConnectionString(uri).getDatabase(), DEFAULT_DATABASE);
            String coleccion = primeroConTexto(propiedades.apply("codigos.coleccion"),
                    entorno.apply("CODIGOS_POSTALES_COLECCION"), argumento(args, 3), DEFAULT_COLLECTION);
            return new Configuracion(Path.of(txt), uri, database, coleccion);
        }

        private static String argumento(String[] args, int posicion) {
            return args.length > posicion ? args[posicion] : null;
        }
    }

    /** Longitud máxima de los textos importados, para revisar que caben en las columnas del domicilio. */
    record Longitudes(int asentamiento, int municipio) {
    }

    /** SEPOMEX publica el archivo en ISO-8859-1; leerlo como UTF-8 dañaría la Ñ y los acentos. */
    static String leerArchivo(Path txt) throws IOException {
        if (!Files.isRegularFile(txt)) {
            throw new IllegalArgumentException("No existe el archivo TXT: " + txt.toAbsolutePath());
        }
        return Files.readString(txt, StandardCharsets.ISO_8859_1);
    }

    /**
     * Un documento por código postal, en el orden del archivo. El encabezado es la primera línea que
     * empieza con {@code d_codigo}; las líneas anteriores (avisos) y las vacías se ignoran.
     */
    static List<Document> agrupar(String contenido) {
        String[] lineas = FIN_DE_LINEA.split(contenido);
        int encabezado = 0;
        while (encabezado < lineas.length && !lineas[encabezado].replace("\uFEFF", "").startsWith(CODIGO)) {
            encabezado++;
        }
        if (encabezado == lineas.length) {
            throw new IllegalArgumentException("No se encontró el encabezado (la línea que empieza con d_codigo)");
        }
        Map<String, Integer> columnas = indexarColumnas(lineas[encabezado]);

        Map<String, Document> porCodigo = new LinkedHashMap<>();
        for (int i = encabezado + 1; i < lineas.length; i++) {
            if (!StringUtils.hasText(lineas[i])) {
                continue;
            }
            String[] campos = SEPARADOR.split(lineas[i], -1);
            String codigo = valor(campos, columnas, CODIGO);
            if (codigo == null || !CINCO_DIGITOS.matcher(codigo).matches()) {
                throw new IllegalArgumentException("Código postal inválido en la línea " + (i + 1));
            }
            Document documento = porCodigo.computeIfAbsent(codigo, clave -> new Document("_id", clave)
                    .append("estado", valor(campos, columnas, ESTADO))
                    .append("municipio", valor(campos, columnas, MUNICIPIO))
                    .append("ciudad", valor(campos, columnas, CIUDAD))
                    .append(ASENTAMIENTOS, new ArrayList<Document>()));
            documento.getList(ASENTAMIENTOS, Document.class).add(new Document(NOMBRE, valor(campos, columnas, ASENTAMIENTO))
                    .append("tipo", valor(campos, columnas, TIPO_ASENTAMIENTO))
                    .append("zona", valor(campos, columnas, ZONA)));
        }
        if (porCodigo.isEmpty()) {
            throw new IllegalArgumentException("El TXT no contiene códigos postales");
        }
        return new ArrayList<>(porCodigo.values());
    }

    static Longitudes longitudesMaximas(List<Document> documentos) {
        int asentamiento = documentos.stream()
                .flatMap(documento -> documento.getList(ASENTAMIENTOS, Document.class).stream())
                .mapToInt(longitud(asentamientoDoc -> asentamientoDoc.getString(NOMBRE)))
                .max().orElse(0);
        int municipio = documentos.stream()
                .mapToInt(longitud(documento -> documento.getString("municipio")))
                .max().orElse(0);
        return new Longitudes(asentamiento, municipio);
    }

    private static ToIntFunction<Document> longitud(Function<Document, String> campo) {
        return documento -> {
            String texto = campo.apply(documento);
            return texto == null ? 0 : texto.length();
        };
    }

    private static Map<String, Integer> indexarColumnas(String encabezado) {
        String[] nombres = SEPARADOR.split(encabezado.replace("\uFEFF", ""), -1);
        Map<String, Integer> columnas = new HashMap<>();
        for (int i = 0; i < nombres.length; i++) {
            columnas.put(nombres[i].trim(), i);
        }
        COLUMNAS.stream()
                .filter(requerida -> !columnas.containsKey(requerida))
                .findFirst()
                .ifPresent(faltante -> {
                    throw new IllegalArgumentException("Falta la columna obligatoria en el TXT: " + faltante);
                });
        return columnas;
    }

    /** Valor recortado de la columna; vacío se guarda como {@code null}. */
    private static String valor(String[] campos, Map<String, Integer> columnas, String columna) {
        int indice = columnas.get(columna);
        if (indice >= campos.length) {
            return null;
        }
        String texto = campos[indice].trim();
        return texto.isEmpty() ? null : texto;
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
