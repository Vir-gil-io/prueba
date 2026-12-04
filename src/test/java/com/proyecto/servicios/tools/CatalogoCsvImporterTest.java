package com.proyecto.servicios.tools;

import com.mongodb.MongoNamespace;
import com.mongodb.bulk.BulkWriteResult;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.model.BulkWriteOptions;
import com.mongodb.client.model.ReplaceOneModel;
import org.bson.Document;
import org.bson.types.Decimal128;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CatalogoCsvImporterTest {

    private static final String ENCABEZADO =
            "﻿_id,servicio,nombreProducto,idServicio,idProducto,idCatTipoServicio,tipoFront,"
                    + "hasDigitoVerificador,precio,showAyuda,tipoReferencia,legend,urlLogo,_class\n";
    private static final String OBJECT_ID = "65a1b2c3d4e5f60718293a4b";

    @Test
    void parseCsvRespetaComillasComasInternasComillasEscapadasYSaltosDeLinea() {
        String csv = "a,\"b,c\",\"di\"\"ce\"\r\n\"linea\nnueva\",,x\n\n";

        assertThat(CatalogoCsvImporter.parseCsv(csv)).containsExactly(
                List.of("a", "b,c", "di\"ce"),
                List.of("linea\nnueva", "", "x"));
    }

    @Test
    void parseCsvAgregaLaUltimaFilaAunqueNoTermineEnSaltoDeLinea() {
        assertThat(CatalogoCsvImporter.parseCsv("a,b\nc,d")).containsExactly(List.of("a", "b"), List.of("c", "d"));
        assertThat(CatalogoCsvImporter.parseCsv("")).isEmpty();
    }

    @Test
    void construyeUnUpsertPorProductoConLosTiposDelCatalogo() {
        String csv = ENCABEZADO
                + OBJECT_ID + ",Telcel,Recarga 50,101,5,1,1,true,50.00,false,Teléfono,\"Diez dígitos, sin espacios\",logo.png,\n";

        List<ReplaceOneModel<Document>> operaciones = CatalogoCsvImporter.construirOperaciones(csv);

        assertThat(operaciones).hasSize(1);
        ReplaceOneModel<Document> operacion = operaciones.get(0);
        assertThat(operacion.getReplaceOptions().isUpsert()).isTrue();
        assertThat(operacion.getFilter()).isEqualTo(new Document("_id", new ObjectId(OBJECT_ID)));
        Document documento = operacion.getReplacement();
        assertThat(documento).containsAllEntriesOf(Map.of(
                "servicio", "Telcel",
                "nombreProducto", "Recarga 50",
                "idServicio", 101,
                "idProducto", 5,
                "idCatTipoServicio", 1,
                "tipoFront", 1,
                "hasDigitoVerificador", true,
                "precio", new Decimal128(new BigDecimal("50.00")),
                "showAyuda", false,
                "legend", "Diez dígitos, sin espacios"));
        assertThat(documento).containsEntry("tipoReferencia", "Teléfono")
                .containsEntry("urlLogo", "logo.png")
                .containsEntry("_class", CatalogoCsvImporter.CLASE_PRODUCTO);
    }

    @Test
    void sinIdUsaServicioYProductoComoClaveYConservaUnIdQueNoEsObjectId() {
        String csv = ENCABEZADO
                + ",Luz,Pago CFE,7,3,,2,,15.5,,,,logo.png,com.otra.Clase\n"
                + "abc-1,Agua,Pago,8,4,,,,,,,,,\n";

        List<ReplaceOneModel<Document>> operaciones = CatalogoCsvImporter.construirOperaciones(csv);

        assertThat(operaciones.get(0).getFilter())
                .isEqualTo(new Document("idServicio", 7).append("idProducto", 3));
        assertThat(operaciones.get(0).getReplacement())
                .doesNotContainKeys("_id", "idCatTipoServicio", "hasDigitoVerificador", "legend")
                .containsEntry("_class", "com.otra.Clase");
        assertThat(operaciones.get(1).getFilter()).isEqualTo(new Document("_id", "abc-1"));
        assertThat(operaciones.get(1).getReplacement()).doesNotContainKeys("precio", "urlLogo");
    }

    @Test
    void rechazaCsvVacioSinRegistrosOSinColumnasObligatorias() {
        assertThatThrownBy(() -> CatalogoCsvImporter.construirOperaciones("\n"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("vacío");
        assertThatThrownBy(() -> CatalogoCsvImporter.construirOperaciones(ENCABEZADO))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("no contiene registros");
        assertThatThrownBy(() -> CatalogoCsvImporter.construirOperaciones("_id,servicio\n1,a\n"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("nombreProducto");
    }

    @Test
    void rechazaEnterosYPreciosInvalidos() {
        assertThatThrownBy(() -> CatalogoCsvImporter.construirOperaciones(
                ENCABEZADO + "1,a,b,uno,1,,,,1,,,,,\n"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("entero inválido");
        assertThatThrownBy(() -> CatalogoCsvImporter.construirOperaciones(
                ENCABEZADO + "1,a,b,1,1,,,,caro,,,,,\n"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Precio inválido");
    }

    @Test
    void laConfiguracionPrefierePropiedadesLuegoEntornoLuegoArgumentosYLuegoValoresPorOmision() {
        Map<String, String> propiedades = Map.of("catalogo.csv", " prop.csv ");
        Map<String, String> entorno = Map.of("CATALOGO_CSV", "env.csv", "MONGODB_COLLECTION", "env_col");

        CatalogoCsvImporter.Configuracion configuracion = CatalogoCsvImporter.Configuracion.resolver(
                new String[]{"arg.csv", "mongodb://servidor:27017/base_uri"}, propiedades::get, entorno::get);

        assertThat(configuracion.csv()).isEqualTo(Path.of("prop.csv"));
        assertThat(configuracion.uri()).isEqualTo("mongodb://servidor:27017/base_uri");
        assertThat(configuracion.database()).isEqualTo("base_uri");
        assertThat(configuracion.coleccion()).isEqualTo("env_col");

        CatalogoCsvImporter.Configuracion porOmision = CatalogoCsvImporter.Configuracion.resolver(
                new String[]{"arg.csv"}, clave -> null, clave -> null);
        assertThat(porOmision.csv()).isEqualTo(Path.of("arg.csv"));
        assertThat(porOmision.uri()).isEqualTo(CatalogoCsvImporter.DEFAULT_URI);
        assertThat(porOmision.database()).isEqualTo(CatalogoCsvImporter.DEFAULT_DATABASE);
        assertThat(porOmision.coleccion()).isEqualTo(CatalogoCsvImporter.DEFAULT_COLLECTION);
    }

    @Test
    void sinRutaDelCsvONoExistiendoElArchivoNoContinua(@TempDir Path directorio) {
        String[] sinArgumentos = {};
        assertThatThrownBy(() -> CatalogoCsvImporter.Configuracion.resolver(sinArgumentos, clave -> null, clave -> null))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("CATALOGO_CSV");
        assertThatThrownBy(() -> CatalogoCsvImporter.leerCsv(directorio.resolve("no-existe.csv")))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("No existe");
    }

    @Test
    void leeElCsvEnUtf8(@TempDir Path directorio) throws IOException {
        Path archivo = Files.writeString(directorio.resolve("catalogo.csv"), "año,ñandú", StandardCharsets.UTF_8);

        assertThat(CatalogoCsvImporter.leerCsv(archivo)).isEqualTo("año,ñandú");
    }

    @Test
    @SuppressWarnings("unchecked")
    void escribeLosReemplazosSinOrdenYDevuelveElResultado() {
        MongoCollection<Document> coleccion = mock(MongoCollection.class);
        BulkWriteResult resultado = BulkWriteResult.acknowledged(0, 1, 0, 1, List.of(), List.of());
        when(coleccion.bulkWrite(anyList(), any(BulkWriteOptions.class))).thenReturn(resultado);
        when(coleccion.getNamespace()).thenReturn(new MongoNamespace("gestopago", "catalogo_productos"));
        when(coleccion.countDocuments()).thenReturn(903L);
        List<ReplaceOneModel<Document>> operaciones = CatalogoCsvImporter.construirOperaciones(
                ENCABEZADO + OBJECT_ID + ",a,b,1,1,,,,1,,,,,\n");

        assertThat(CatalogoCsvImporter.escribir(coleccion, operaciones)).isSameAs(resultado);
        ArgumentCaptor<BulkWriteOptions> opciones = ArgumentCaptor.forClass(BulkWriteOptions.class);
        verify(coleccion).bulkWrite(eq(operaciones), opciones.capture());
        assertThat(opciones.getValue().isOrdered()).isFalse();
    }
}
