package com.proyecto.servicios.tools;

import com.proyecto.servicios.entity.catalogo.CodigoPostalSepomex;
import com.proyecto.servicios.tools.CodigosPostalesTxtImporter.Configuracion;
import com.proyecto.servicios.tools.CodigosPostalesTxtImporter.Longitudes;
import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.data.mongodb.core.convert.MappingMongoConverter;
import org.springframework.data.mongodb.core.convert.NoOpDbRefResolver;
import org.springframework.data.mongodb.core.mapping.MongoMappingContext;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * El archivo de prueba se arma aquí con datos inventados (no se copia nada del archivo de SEPOMEX) y se
 * escribe como lo publica Correos de México: ISO-8859-1, fin de línea CRLF y una línea de aviso antes
 * del encabezado.
 */
class CodigosPostalesTxtImporterTest {

    private static final String ENCABEZADO = "d_codigo|d_asenta|d_tipo_asenta|D_mnpio|d_estado|d_ciudad|d_CP|"
            + "c_estado|c_oficina|c_CP|c_tipo_asenta|c_mnpio|id_asenta_cpcons|d_zona|c_cve_ciudad";
    private static final List<String> FILAS = List.of(
            "99001|Peña Blanca|Colonia|Villa Inventada|Estado Ficticio|Ciudad Ficticia|99001|40|99001||09|001|0001|Urbano|01",
            "99001|Arboledas del Sur|Fraccionamiento|Villa Inventada|Estado Ficticio|Ciudad Ficticia|99001|40|99001||21|001|0002|Urbano|01",
            "99002|Rancho Uno|Ranchería|Municipio Lejano|Estado Ficticio||99002|40|99002||29|002|0003|Rural|");

    @TempDir
    Path carpeta;

    @Test
    void leeLatin1ConCrlfYConservaLaEnie() throws IOException {
        List<Document> documentos = CodigosPostalesTxtImporter.agrupar(
                CodigosPostalesTxtImporter.leerArchivo(archivoLatin1ConCrlf()));

        assertThat(documentos).hasSize(2);
        assertThat(nombres(documentos.get(0))).contains("Peña Blanca");
        assertThat(documentos.get(1).getList("asentamientos", Document.class).get(0).getString("tipo"))
                .isEqualTo("Ranchería");
        assertThat(documentos).allSatisfy(documento -> assertThat(documento.toJson()).doesNotContain("\\r"));
    }

    @Test
    void agrupaAsentamientosPorCodigo() throws IOException {
        List<Document> documentos = CodigosPostalesTxtImporter.agrupar(
                CodigosPostalesTxtImporter.leerArchivo(archivoLatin1ConCrlf()));

        Document primero = documentos.get(0);
        assertThat(primero.getString("_id")).isEqualTo("99001");
        assertThat(primero.getString("estado")).isEqualTo("Estado Ficticio");
        assertThat(primero.getString("municipio")).isEqualTo("Villa Inventada");
        assertThat(primero.getString("ciudad")).isEqualTo("Ciudad Ficticia");
        assertThat(nombres(primero)).containsExactly("Peña Blanca", "Arboledas del Sur");
        assertThat(primero.getList("asentamientos", Document.class).get(1))
                .containsEntry("tipo", "Fraccionamiento").containsEntry("zona", "Urbano");

        Document segundo = documentos.get(1);
        assertThat(segundo.getString("_id")).isEqualTo("99002");
        assertThat(segundo.getString("ciudad")).as("SEPOMEX deja la ciudad vacía en zonas rurales").isNull();
        assertThat(nombres(segundo)).containsExactly("Rancho Uno");
    }

    @Test
    void localizaElEncabezadoAunqueHayaLineasPrevias() {
        String contenido = String.join("\n", "Aviso de prueba", "", "Otra línea de aviso", ENCABEZADO, FILAS.get(2), "");

        assertThat(CodigosPostalesTxtImporter.agrupar(contenido)).extracting(documento -> documento.getString("_id"))
                .containsExactly("99002");
        assertThatThrownBy(() -> CodigosPostalesTxtImporter.agrupar("Aviso\n" + FILAS.get(0)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("d_codigo");
    }

    @Test
    void reportaLongitudesMaximas() throws IOException {
        List<Document> documentos = CodigosPostalesTxtImporter.agrupar(
                CodigosPostalesTxtImporter.leerArchivo(archivoLatin1ConCrlf()));

        assertThat(CodigosPostalesTxtImporter.longitudesMaximas(documentos))
                .isEqualTo(new Longitudes("Arboledas del Sur".length(), "Municipio Lejano".length()));
    }

    /** Lo que escribe el importador debe leerse tal cual con la entidad que usa la aplicación. */
    @Test
    void elDocumentoImportadoSeLeeComoCodigoPostalSepomex() throws IOException {
        Document importado = CodigosPostalesTxtImporter.agrupar(
                CodigosPostalesTxtImporter.leerArchivo(archivoLatin1ConCrlf())).get(0);
        MongoMappingContext contexto = new MongoMappingContext();
        contexto.afterPropertiesSet();
        MappingMongoConverter convertidor = new MappingMongoConverter(NoOpDbRefResolver.INSTANCE, contexto);
        convertidor.afterPropertiesSet();

        CodigoPostalSepomex leido = convertidor.read(CodigoPostalSepomex.class, importado);

        assertThat(leido.codigoPostal()).isEqualTo("99001");
        assertThat(leido.municipio()).isEqualTo("Villa Inventada");
        assertThat(leido.asentamientos()).containsExactly(
                new CodigoPostalSepomex.Asentamiento("Peña Blanca", "Colonia", "Urbano"),
                new CodigoPostalSepomex.Asentamiento("Arboledas del Sur", "Fraccionamiento", "Urbano"));
    }

    @Test
    void resolverUsaArgumentosPropiedadesYEntorno() {
        Map<String, String> propiedades = Map.of("codigos.txt", "desde-propiedad.txt");
        Map<String, String> entorno = Map.of(
                "MONGODB_URI", "mongodb://servidor:27017/base",
                "MONGODB_COLLECTION", "catalogo_productos");

        Configuracion configuracion = Configuracion.resolver(new String[]{"desde-argumento.txt"},
                propiedades::get, entorno::get);

        assertThat(configuracion.txt()).isEqualTo(Path.of("desde-propiedad.txt"));
        assertThat(configuracion.uri()).isEqualTo("mongodb://servidor:27017/base");
        assertThat(configuracion.database()).isEqualTo("base");
        assertThat(configuracion.coleccion()).as("no usa la colección del catálogo de productos")
                .isEqualTo("codigos_postales");

        Configuracion porArgumentos = Configuracion.resolver(new String[]{"cp.txt"}, clave -> null, clave -> null);
        assertThat(porArgumentos.txt()).isEqualTo(Path.of("cp.txt"));
        assertThat(porArgumentos.database()).isEqualTo("gestopago");
        assertThatThrownBy(() -> Configuracion.resolver(new String[0], clave -> null, clave -> null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private Path archivoLatin1ConCrlf() throws IOException {
        String contenido = "Catálogo de prueba con datos inventados\r\n" + ENCABEZADO + "\r\n"
                + String.join("\r\n", FILAS) + "\r\n";
        Path ruta = carpeta.resolve("codigos.txt");
        Files.write(ruta, contenido.getBytes(StandardCharsets.ISO_8859_1));
        return ruta;
    }

    private static List<String> nombres(Document codigoPostal) {
        return codigoPostal.getList("asentamientos", Document.class).stream()
                .map(asentamiento -> asentamiento.getString("nombre"))
                .toList();
    }
}
