package com.proyecto.servicios.pagos;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayway.jsonpath.JsonPath;
import com.proyecto.servicios.client.CifradorGestoPago;
import com.proyecto.servicios.client.GestoPagoAuthClient;
import com.proyecto.servicios.enums.Rol;
import com.proyecto.servicios.model.pagos.PagoServicioRequest;
import com.proyecto.servicios.onboarding.DatosPrueba;
import com.proyecto.servicios.repositorys.catalogo.CatalogoProductoRepository;
import com.proyecto.servicios.security.UsuarioAutenticado;
import com.proyecto.servicios.service.ConciliacionPagoService;
import com.proyecto.servicios.service.PagoServicioService;
import com.proyecto.servicios.service.correo.EnvioBandejaCorreo;
import com.proyecto.servicios.service.correo.MensajeCorreo;
import com.proyecto.servicios.service.exception.SaldoInsuficienteException;
import com.proyecto.servicios.service.pagos.DatosPago;
import com.proyecto.servicios.soporte.AutenticacionPrueba;
import com.proyecto.servicios.soporte.BuzonCorreoPrueba;
import com.proyecto.servicios.soporte.CorreoPruebaConfig;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Flujo completo de un pago de servicio sobre la aplicación real (H2 con las migraciones Flyway,
 * Spring Security con JWT, Feign, cifrado AES y manejo global de errores). GestoPago se reemplaza por
 * {@link SimuladorGestoPago}, un servidor HTTP local: nunca se envían ventas al proveedor real.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(CorreoPruebaConfig.class)
@TestPropertySource(properties = {
        "seguridad.jwt.secreto=clave-de-pruebas-de-integracion-32-bytes",
        "seguridad.bcrypt-costo=4",
        "onboarding.saldo-inicial=1000.00",
        "gestopago.service.token=token-de-pruebas",
        "gestopago.service.api-key=api-key-de-pruebas",
        "gestopago.transaccion.clave-cifrado=AAECAwQFBgcICQoLDA0ODxAREhMUFRYXGBkaGxwdHh8=",
        "gestopago.transaccion.vector-cifrado=oKGio6SlpqeoqaqrrK2urw==",
        "spring.cloud.openfeign.client.config.gestoPagoTransaccion.read-timeout=1500",
        "pagos.conciliacion.habilitada=false",
        "pagos.espera-confirmacion=1ms",
        "correo.bandeja.habilitada=false",
        "seguridad.segundo-factor.max-envios-por-hora=1000",
        "seguridad.segundo-factor.espera-reenvio=0s"
})
class PagoServicioIntegrationTest {

    private static final SimuladorGestoPago GESTOPAGO = iniciarSimulador();
    private static final String CURP_B = "GOMA850220MJCMRN04";
    private static final String RFC_B = "GOMA850220XY2";
    private static final String CORREO_B = "ana.gomez@correo.com";

    @Autowired
    private MockMvc mvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private CifradorGestoPago cifrador;
    @Autowired
    private ConciliacionPagoService conciliacionPagoService;
    @Autowired
    private PagoServicioService pagoServicioService;
    @Autowired
    private BuzonCorreoPrueba buzon;
    @Autowired
    private EnvioBandejaCorreo envioBandejaCorreo;

    @MockBean
    private GestoPagoAuthClient gestoPagoAuthClient;
    @MockBean
    private CatalogoProductoRepository catalogoProductoRepository;

    private String token;
    private String numeroCuenta;
    private Integer clienteId;

    @DynamicPropertySource
    static void urlDelSimulador(DynamicPropertyRegistry registro) {
        registro.add("gestopago.service.url", GESTOPAGO::url);
    }

    @AfterAll
    static void detenerSimulador() {
        GESTOPAGO.close();
    }

    @BeforeEach
    void preparar() throws Exception {
        jdbcTemplate.update("DELETE FROM notificaciones_correo");
        jdbcTemplate.update("DELETE FROM bitacora_gestopago");
        jdbcTemplate.update("DELETE FROM movimientos_cuenta");
        jdbcTemplate.update("DELETE FROM pagos_servicio");
        jdbcTemplate.update("DELETE FROM usuarios WHERE cliente_id IS NOT NULL");
        jdbcTemplate.update("DELETE FROM cuentas");
        jdbcTemplate.update("DELETE FROM domicilios");
        jdbcTemplate.update("DELETE FROM clientes");
        GESTOPAGO.reiniciar();
        catalogo();

        String registro = registrar(DatosPrueba.registro());
        numeroCuenta = JsonPath.read(registro, "$.datos.cuenta.numeroCuenta");
        clienteId = JsonPath.read(registro, "$.datos.cliente.id");
        token = login(DatosPrueba.CORREO);
    }

    @Test
    void pagoDeServicioAplicadoDescuentaCifraLaCargaYEsIdempotente() throws Exception {
        String clave = UUID.randomUUID().toString();
        String respuesta = pagar(servicio(clave, "601.99"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.codigo").value(0))
                .andExpect(jsonPath("$.mensaje").value("Pago aplicado"))
                .andExpect(jsonPath("$.datos.estatus").value("APLICADO"))
                .andExpect(jsonPath("$.datos.monto").value(601.99))
                .andExpect(jsonPath("$.datos.comision").value(10.0))
                .andExpect(jsonPath("$.datos.total").value(611.99))
                .andExpect(jsonPath("$.datos.numeroAutorizacion").value("100074211"))
                .andExpect(content().string(not(containsString("154997"))))
                .andExpect(content().string(not(containsString("token-de-pruebas"))))
                .andExpect(content().string(not(containsString("upc"))))
                .andReturn().getResponse().getContentAsString();
        assertThat(saldo()).isEqualByComparingTo("388.01");

        SimuladorGestoPago.Peticion enviada = unicaPeticion();
        assertThat(enviada.metodo()).isEqualTo("POST");
        assertThat(enviada.ruta()).isEqualTo("/sistema/service/sendTx.do");
        assertThat(enviada.query()).as("la carga nunca viaja en la URL").isNull();
        assertThat(enviada.authorization()).isEqualTo("Bearer token-de-pruebas");
        assertThat(enviada.apiKey()).isEqualTo("api-key-de-pruebas");
        assertThat(enviada.contentType()).startsWith(MediaType.APPLICATION_FORM_URLENCODED_VALUE);
        assertThat(enviada.formulario()).containsOnlyKeys("random", "signed");
        JsonNode carga = objectMapper.readTree(cifrador.descifrar(enviada.formulario().get("signed")));
        assertThat(carga.get("idServicio").asInt()).isEqualTo(76);
        assertThat(carga.get("idProducto").asInt()).isEqualTo(205);
        assertThat(carga.get("telefono").asText()).isEqualTo("1111111111");
        assertThat(carga.get("referencia").asText()).isEqualTo("25720381");
        assertThat(carga.get("montoPago").decimalValue()).isEqualByComparingTo("601.99");
        assertThat(carga.get("upc").asText()).matches("OB[A-Z0-9]{13}");
        assertThat(carga.get("horaLocal").asText()).matches("\\d{14}");
        assertThat(carga.get("unidad").asText()).isEqualTo("ONBOARDING");

        Map<String, Object> bitacora = jdbcTemplate.queryForMap(
                "SELECT operacion, resultado, codigo_respuesta, solicitud FROM bitacora_gestopago");
        assertThat(bitacora).containsEntry("OPERACION", "SEND_TX").containsEntry("RESULTADO", "RESPONDIDA")
                .containsEntry("CODIGO_RESPUESTA", "01");
        assertThat((String) bitacora.get("SOLICITUD")).contains(carga.get("upc").asText()).doesNotContain("token");
        assertThat(movimientos()).containsExactly("CARGO");

        // La misma clave con los mismos datos: mismo pago, sin otro cargo ni otra venta.
        Number folio = JsonPath.read(respuesta, "$.datos.id");
        pagar(servicio(clave, "601.99"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.datos.id").value(folio.longValue()))
                .andExpect(jsonPath("$.mensaje").value(containsString("ya se había recibido")));
        // La misma clave con otros datos: conflicto.
        pagar(servicio(clave, "100.00"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.tipo").value("CLAVE_IDEMPOTENCIA_REUTILIZADA"));
        // Los mismos datos con otra clave (doble clic): duplicado.
        pagar(servicio(UUID.randomUUID().toString(), "601.99"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.tipo").value("PAGO_DUPLICADO"));

        assertThat(saldo()).isEqualByComparingTo("388.01");
        assertThat(GESTOPAGO.peticiones()).hasSize(1);
    }

    @Test
    void rechazoDelProveedorReintegraElSaldoSinExponerSuMensaje() throws Exception {
        GESTOPAGO.responder(SimuladorGestoPago.xml(SimuladorGestoPago.SALDO_INSUFICIENTE));

        pagar(servicio(UUID.randomUUID().toString(), "601.99"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.codigo").value(1))
                .andExpect(jsonPath("$.tipo").value("PAGO_RECHAZADO"))
                .andExpect(jsonPath("$.mensaje").value(containsString("reintegró")))
                .andExpect(jsonPath("$.mensaje").value(not(containsString("Saldo insuficiente"))));

        assertThat(saldo()).isEqualByComparingTo("1000.00");
        assertThat(movimientos()).containsExactly("CARGO", "REINTEGRO");
        consultar("{\"estatus\": \"RECHAZADO\"}").andExpect(jsonPath("$.datos.totalElementos").value(1));
    }

    @Test
    void tokenExpiradoNoProcesaLaVentaYReintegra() throws Exception {
        GESTOPAGO.responder(SimuladorGestoPago.estado(403, SimuladorGestoPago.TOKEN_EXPIRADO));

        pagar(servicio(UUID.randomUUID().toString(), "601.99"))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.tipo").value("PAGO_NO_PROCESADO"))
                .andExpect(content().string(not(containsString("EXPIRED"))));

        assertThat(saldo()).isEqualByComparingTo("1000.00");
        Map<String, Object> bitacora = jdbcTemplate.queryForMap("SELECT resultado, http_status FROM bitacora_gestopago");
        assertThat(bitacora.get("RESULTADO")).isEqualTo("NO_PROCESADA");
        assertThat(((Number) bitacora.get("HTTP_STATUS")).intValue()).isEqualTo(403);
    }

    @Test
    void pagoAplicadoEnviaUnComprobante() throws Exception {
        pagar(servicio(UUID.randomUUID().toString(), "601.99")).andExpect(status().isCreated());

        assertThat(comprobantes()).isEqualTo(1);
        envioBandejaCorreo.procesar();
        List<MensajeCorreo> recibidos = buzon.mensajesPara(DatosPrueba.CORREO).stream()
                .filter(mensaje -> mensaje.asunto().startsWith("Comprobante de tu pago")).toList();
        assertThat(recibidos).hasSize(1);
        assertThat(recibidos.get(0).texto()).doesNotContain("25720381").contains("•••• 0381");
    }

    @Test
    void timeoutNoSeAsumeComoFallaYLaConciliacionConfirmaLaVenta() throws Exception {
        GESTOPAGO.responder(SimuladorGestoPago.lenta(SimuladorGestoPago.EXITO_SERVICIO.formatted("100074211"), 3000));

        String respuesta = pagar(servicio(UUID.randomUUID().toString(), "601.99"))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.datos.estatus").value("EN_VERIFICACION"))
                .andExpect(jsonPath("$.mensaje").value(containsString("retenido")))
                .andReturn().getResponse().getContentAsString();
        assertThat(saldo()).as("ante la duda el saldo queda retenido").isEqualByComparingTo("388.01");

        GESTOPAGO.responder(SimuladorGestoPago.xml(SimuladorGestoPago.CONFIRMADA));
        assertThat(conciliacionPagoService.conciliarPendientes()).isEqualTo(1);

        Number folio = JsonPath.read(respuesta, "$.datos.id");
        consultar("{\"id\": " + folio + "}")
                .andExpect(jsonPath("$.datos.contenido[0].estatus").value("APLICADO"))
                .andExpect(jsonPath("$.datos.contenido[0].numeroAutorizacion").value("100024988"));
        assertThat(saldo()).isEqualByComparingTo("388.01");

        List<SimuladorGestoPago.Peticion> peticiones = GESTOPAGO.peticiones();
        assertThat(peticiones).extracting(SimuladorGestoPago.Peticion::ruta)
                .containsExactly("/sistema/service/sendTx.do", "/sistema/service/confirmTx.do");
        assertThat(cifrador.descifrar(peticiones.get(1).formulario().get("signed")))
                .as("confirmTx repite exactamente los parámetros de sendTx")
                .isEqualTo(cifrador.descifrar(peticiones.get(0).formulario().get("signed")));
        assertThat(jdbcTemplate.queryForList("SELECT resultado FROM bitacora_gestopago ORDER BY id", String.class))
                .containsExactly("SIN_CONFIRMAR", "RESPONDIDA");
        assertThat(comprobantes()).as("el comprobante sale cuando la conciliación confirma la venta").isEqualTo(1);
    }

    @Test
    void codigo82QuedaEnVerificacionYSiConfirmTxDiceNoAplicadaSeReintegra() throws Exception {
        GESTOPAGO.responder(SimuladorGestoPago.xml(SimuladorGestoPago.TIEMPO_AGOTADO),
                SimuladorGestoPago.xml(SimuladorGestoPago.NO_APLICADA));

        String respuesta = pagar(servicio(UUID.randomUUID().toString(), "250.00"))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.datos.estatus").value("EN_VERIFICACION"))
                .andReturn().getResponse().getContentAsString();
        assertThat(saldo()).isEqualByComparingTo("740.00");

        Number folio = JsonPath.read(respuesta, "$.datos.id");
        mvc.perform(autenticada(post("/pagos/verificacion"), "{\"id\": " + folio + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.datos.estatus").value("RECHAZADO"));
        assertThat(saldo()).isEqualByComparingTo("1000.00");
        assertThat(movimientos()).containsExactly("CARGO", "REINTEGRO");
    }

    @Test
    void productoCanjeableEntregaElPinSoloAlClienteYNoQuedaEnLaBitacora() throws Exception {
        GESTOPAGO.responder(SimuladorGestoPago.xml(SimuladorGestoPago.EXITO_CANJEABLE));
        PagoServicioRequest canjeable = new PagoServicioRequest(UUID.randomUUID().toString(), numeroCuenta, 178, 7030,
                null, null, new BigDecimal("300.00"));

        pagar(json(canjeable))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.datos.pin").value("40919958"))
                .andExpect(jsonPath("$.datos.instrucciones").value(containsString("ingresa el codigo")))
                .andExpect(jsonPath("$.datos.telefono").doesNotExist());

        JsonNode carga = objectMapper.readTree(cifrador.descifrar(unicaPeticion().formulario().get("signed")));
        assertThat(carga.get("telefono").asText()).isEqualTo("#1111111111");
        assertThat(carga.has("montoPago")).as("las recargas no envían montoPago").isFalse();
        assertThat(jdbcTemplate.queryForObject("SELECT respuesta FROM bitacora_gestopago", String.class))
                .contains("<PIN>****</PIN>").doesNotContain("40919958");
    }

    @Test
    void solicitudesInvalidasOManipuladasSeRechazanSinCobrarNiLlamarAlProveedor() throws Exception {
        String clave = UUID.randomUUID().toString();
        mvc.perform(post("/pagos").contentType(MediaType.APPLICATION_JSON).content(servicio(clave, "10.00")))
                .andExpect(status().isUnauthorized());

        pagar(servicio(clave, "10.00").replace("}", ", \"comision\": 0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.tipo").value("CAMPO_NO_PERMITIDO"));
        pagar(servicio(clave, "10.001"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores[0].campo").value("monto"));
        pagar(servicio(clave, "-5"))
                .andExpect(status().isBadRequest());
        pagar(json(new PagoServicioRequest(clave, numeroCuenta, 133, 582, null, "5555555551", new BigDecimal("1.00"))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.tipo").value("MONTO_INVALIDO"));
        pagar(json(new PagoServicioRequest(clave, numeroCuenta, 999, 999, "123", null, new BigDecimal("10.00"))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.tipo").value("PRODUCTO_NO_DISPONIBLE"));
        pagar(servicio(clave, "5000.00"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.tipo").value("SALDO_INSUFICIENTE"));

        String otraCuenta = JsonPath.read(registrar(DatosPrueba.registro(CURP_B, RFC_B, CORREO_B,
                LocalDate.of(1985, 2, 20))), "$.datos.cuenta.numeroCuenta");
        pagar(servicio(clave, "10.00").replace(numeroCuenta, otraCuenta))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.tipo").value("OPERACION_NO_AUTORIZADA"));

        assertThat(saldo()).isEqualByComparingTo("1000.00");
        assertThat(GESTOPAGO.peticiones()).isEmpty();
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM pagos_servicio", Integer.class)).isZero();
    }

    @Test
    void pagosSimultaneosNoPuedenGastarElMismoSaldo() throws Exception {
        UsuarioAutenticado usuario = new UsuarioAutenticado(null, clienteId, DatosPrueba.CORREO, Rol.CLIENTE);
        CountDownLatch salida = new CountDownLatch(1);
        ExecutorService hilos = Executors.newFixedThreadPool(2);
        try {
            List<Future<Object>> resultados = new ArrayList<>();
            for (String referencia : List.of("1111", "2222")) {
                PagoServicioRequest solicitud = new PagoServicioRequest(UUID.randomUUID().toString(), numeroCuenta,
                        76, 205, referencia, null, new BigDecimal("601.99"));
                Callable<Object> pago = () -> {
                    salida.await();
                    try {
                        return pagoServicioService.pagar(solicitud, usuario);
                    } catch (RuntimeException e) {
                        return e;
                    }
                };
                resultados.add(hilos.submit(pago));
            }
            salida.countDown();
            List<Object> obtenidos = new ArrayList<>();
            for (Future<Object> resultado : resultados) {
                obtenidos.add(resultado.get());
            }
            assertThat(obtenidos).filteredOn(r -> r instanceof PagoServicioService.ResultadoPago).hasSize(1);
            assertThat(obtenidos).filteredOn(r -> r instanceof SaldoInsuficienteException).hasSize(1);
        } finally {
            hilos.shutdownNow();
        }
        assertThat(saldo()).isEqualByComparingTo("388.01");
        assertThat(GESTOPAGO.peticiones()).hasSize(1);
    }

    @Test
    void cadaClienteConsultaSoloSusPagos() throws Exception {
        pagar(servicio(UUID.randomUUID().toString(), "100.00")).andExpect(status().isCreated());
        consultar("{}").andExpect(status().isOk()).andExpect(jsonPath("$.datos.totalElementos").value(1));

        registrar(DatosPrueba.registro(CURP_B, RFC_B, CORREO_B, LocalDate.of(1985, 2, 20)));
        String tokenB = login(CORREO_B);
        mvc.perform(post("/pagos/consulta").contentType(MediaType.APPLICATION_JSON).content("{}")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.datos.totalElementos").value(0));
        Number folio = jdbcTemplate.queryForObject("SELECT id FROM pagos_servicio", Number.class);
        mvc.perform(post("/pagos/verificacion").contentType(MediaType.APPLICATION_JSON).content("{\"id\": " + folio + "}")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenB))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.tipo").value("PAGO_NO_ENCONTRADO"));
    }

    @Test
    void consultaPorClaveDeIdempotenciaEncuentraSoloElPagoPropio() throws Exception {
        String clave = UUID.randomUUID().toString();
        pagar(servicio(clave, "100.00")).andExpect(status().isCreated());
        pagar(servicio(UUID.randomUUID().toString(), "50.00")).andExpect(status().isCreated());
        String criterios = "{\"claveIdempotencia\": \"" + clave + "\"}";

        consultar(criterios)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.datos.totalElementos").value(1))
                .andExpect(jsonPath("$.datos.contenido[0].monto").value(100.0));

        registrar(DatosPrueba.registro(CURP_B, RFC_B, CORREO_B, LocalDate.of(1985, 2, 20)));
        String tokenB = login(CORREO_B);
        mvc.perform(post("/pagos/consulta").contentType(MediaType.APPLICATION_JSON).content(criterios)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.datos.totalElementos").value(0));
    }

    // ------------------------------------------------------------------ utilidades

    private void catalogo() {
        when(catalogoProductoRepository.findFirstByIdServicioAndIdProducto(76, 205))
                .thenReturn(Optional.of(DatosPago.productoServicio()));
        when(catalogoProductoRepository.findFirstByIdServicioAndIdProducto(133, 582))
                .thenReturn(Optional.of(DatosPago.productoRecarga()));
        when(catalogoProductoRepository.findFirstByIdServicioAndIdProducto(178, 7030))
                .thenReturn(Optional.of(DatosPago.productoCanjeable()));
        when(catalogoProductoRepository.findFirstByIdServicioAndIdProducto(999, 999)).thenReturn(Optional.empty());
    }

    private String servicio(String clave, String monto) {
        return "{\"claveIdempotencia\": \"" + clave + "\", \"numeroCuenta\": \"" + numeroCuenta + "\", "
                + "\"idServicio\": 76, \"idProducto\": 205, \"referencia\": \"25720381\", \"monto\": " + monto + "}";
    }

    private String json(Object contenido) throws Exception {
        return objectMapper.writeValueAsString(contenido);
    }

    private ResultActions pagar(String cuerpo) throws Exception {
        return mvc.perform(autenticada(post("/pagos"), cuerpo));
    }

    private ResultActions consultar(String criterios) throws Exception {
        return mvc.perform(autenticada(post("/pagos/consulta"), criterios));
    }

    private MockHttpServletRequestBuilder autenticada(MockHttpServletRequestBuilder peticion, String cuerpo) {
        return peticion.contentType(MediaType.APPLICATION_JSON).content(cuerpo)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
    }

    private Integer comprobantes() {
        return jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM notificaciones_correo WHERE tipo = 'COMPROBANTE_PAGO'", Integer.class);
    }

    private BigDecimal saldo() {
        return jdbcTemplate.queryForObject("SELECT saldo FROM cuentas WHERE numero_cuenta = ?", BigDecimal.class, numeroCuenta);
    }

    private List<String> movimientos() {
        return jdbcTemplate.queryForList("SELECT tipo FROM movimientos_cuenta ORDER BY id", String.class);
    }

    private SimuladorGestoPago.Peticion unicaPeticion() {
        assertThat(GESTOPAGO.peticiones()).hasSize(1);
        return GESTOPAGO.peticiones().get(0);
    }

    private String registrar(Object registro) throws Exception {
        return mvc.perform(post("/clientes").contentType(MediaType.APPLICATION_JSON).content(json(registro)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
    }

    private String login(String correo) throws Exception {
        return AutenticacionPrueba.iniciarSesion(mvc, objectMapper, buzon, correo, DatosPrueba.PASSWORD);
    }

    private static SimuladorGestoPago iniciarSimulador() {
        try {
            return new SimuladorGestoPago();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
