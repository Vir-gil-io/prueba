package com.proyecto.servicios.onboarding;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayway.jsonpath.JsonPath;
import com.proyecto.servicios.client.GestoPagoAuthClient;
import com.proyecto.servicios.model.onboarding.LoginRequest;
import com.proyecto.servicios.model.onboarding.RegistroClienteRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Prueba de punta a punta sobre la aplicación completa: H2 con las migraciones Flyway reales,
 * Spring Security con JWT, validaciones y manejo de errores. GestoPago se simula para no hacer
 * llamadas externas al arrancar.
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "seguridad.jwt.secreto=clave-de-pruebas-de-integracion-32-bytes",
        "seguridad.bcrypt-costo=4",
        "seguridad.login.max-intentos=3",
        "onboarding.saldo-inicial=0.00"
})
class OnboardingApiIntegrationTest {

    private static final String CURP_A = "PELJ900515HDFRPN09";
    private static final String RFC_A = "PELJ900515AB1";
    private static final String CORREO_A = "juan.perez@correo.com";
    private static final String CURP_B = "GOMA850220MJCMRN05";
    private static final String RFC_B = "GOMA850220XY2";

    @Autowired
    private MockMvc mvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    @MockBean
    private GestoPagoAuthClient gestoPagoAuthClient;

    @BeforeEach
    void limpiarBase() {
        jdbcTemplate.update("DELETE FROM usuarios");
        jdbcTemplate.update("DELETE FROM cuentas");
        jdbcTemplate.update("DELETE FROM domicilios");
        jdbcTemplate.update("DELETE FROM clientes");
    }

    @Test
    void registroCreaClienteCuentaActivaYUsuarioSinExponerLaContrasena() throws Exception {
        MvcResult resultado = mvc.perform(json(post("/clientes"), DatosPrueba.registro()))
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.LOCATION, matchesPattern(".*/clientes/\\d+")))
                .andExpect(jsonPath("$.cliente.datosPersonales.nombre").value("JOSE"))
                .andExpect(jsonPath("$.cliente.datosPersonales.apellidoPaterno").value("PEREZ"))
                .andExpect(jsonPath("$.cliente.activo").value(true))
                .andExpect(jsonPath("$.cuenta.estatus").value("ACTIVA"))
                .andExpect(jsonPath("$.cuenta.saldo").value(0.0))
                .andExpect(jsonPath("$.cuenta.numeroCuenta").value(matchesPattern("\\d{10}")))
                .andExpect(jsonPath("$.usuario.correo").value(CORREO_A))
                .andExpect(jsonPath("$.usuario.activo").value(true))
                .andReturn();

        String cuerpo = resultado.getResponse().getContentAsString();
        assertThat(cuerpo).doesNotContain("password").doesNotContain(DatosPrueba.PASSWORD);
        String hash = jdbcTemplate.queryForObject("SELECT password FROM usuarios WHERE correo = ?", String.class, CORREO_A);
        assertThat(hash).startsWith("$2a$04$").hasSize(60);
    }

    @Test
    void consultasProtegidasConTokenJwt() throws Exception {
        String registro = registrar(DatosPrueba.registro());
        Integer clienteId = JsonPath.read(registro, "$.cliente.id");
        String numeroCuenta = JsonPath.read(registro, "$.cuenta.numeroCuenta");
        String token = login(CORREO_A, DatosPrueba.PASSWORD);

        mvc.perform(get("/clientes/" + clienteId)).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.tipo").value("NO_AUTENTICADO"))
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"));
        mvc.perform(get("/clientes/" + clienteId).header(HttpHeaders.AUTHORIZATION, "Bearer token.invalido.x"))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.tipo").value("TOKEN_INVALIDO"));

        mvc.perform(conToken(get("/clientes/" + clienteId), token)).andExpect(status().isOk())
                .andExpect(jsonPath("$.datosPersonales.curp").value(CURP_A));
        mvc.perform(conToken(get("/clientes").param("curp", CURP_A.toLowerCase()), token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(clienteId));
        mvc.perform(conToken(get("/clientes").param("rfc", RFC_A), token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(clienteId));
        mvc.perform(conToken(get("/clientes").param("correo", "Juan.Perez@Correo.com"), token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(clienteId));
        mvc.perform(conToken(get("/clientes").param("numeroCuenta", numeroCuenta), token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(clienteId));
        mvc.perform(conToken(get("/clientes").param("nombre", "josé").param("apellidoPaterno", "perez"), token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElementos").value(1));
        mvc.perform(conToken(get("/clientes").param("activo", "true")
                        .param("fechaDesde", LocalDate.now().minusDays(1).toString())
                        .param("fechaHasta", LocalDate.now().plusDays(1).toString()), token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.contenido[0].id").value(clienteId));
        mvc.perform(conToken(get("/clientes").param("curp", CURP_B), token))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.tipo").value("CLIENTE_NO_ENCONTRADO"));

        mvc.perform(conToken(get("/cuentas/" + numeroCuenta), token)).andExpect(status().isOk())
                .andExpect(jsonPath("$.clienteId").value(clienteId));
        mvc.perform(conToken(get("/cuentas/" + numeroCuenta + "/saldo"), token)).andExpect(status().isOk())
                .andExpect(jsonPath("$.saldo").value(0.0)).andExpect(jsonPath("$.estatus").value("ACTIVA"));
        mvc.perform(conToken(get("/cuentas").param("clienteId", clienteId.toString()).param("estatus", "ACTIVA"), token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElementos").value(1));
        mvc.perform(conToken(get("/usuarios/filtro").param("correo", CORREO_A), token)).andExpect(status().isOk())
                .andExpect(jsonPath("$.contenido[0].clienteId").value(clienteId))
                .andExpect(jsonPath("$.contenido[0].password").doesNotExist());
    }

    @Test
    void unicidadDeCurpRfcYCorreo() throws Exception {
        registrar(DatosPrueba.registro());

        mvc.perform(json(post("/clientes"), DatosPrueba.registro()))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.tipo").value("CLIENTE_YA_REGISTRADO"));
        mvc.perform(json(post("/clientes"), DatosPrueba.registro(CURP_A, RFC_B, "otro@correo.com", LocalDate.of(1990, 5, 15))))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.tipo").value("CURP_DUPLICADA"));
        mvc.perform(json(post("/clientes"), DatosPrueba.registro(CURP_B, RFC_A, "otro@correo.com", LocalDate.of(1990, 5, 15))))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.tipo").value("RFC_DUPLICADO"));
        mvc.perform(json(post("/clientes"), DatosPrueba.registro(CURP_B, RFC_B, "JUAN.PEREZ@correo.com", LocalDate.of(1985, 2, 20))))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.tipo").value("CORREO_DUPLICADO"));
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM clientes", Integer.class)).isEqualTo(1);
    }

    @Test
    void validacionesDevuelven400ConElDetallePorCampo() throws Exception {
        RegistroClienteRequest menor = DatosPrueba.registro(CURP_B, RFC_B, "menor@correo.com", LocalDate.now().minusYears(17));

        mvc.perform(json(post("/clientes"), menor))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.tipo").value("ERROR_VALIDACION"))
                .andExpect(jsonPath("$.errores[*].campo").value(hasItem("datosPersonales.fechaNacimiento")));

        String sinFormato = objectMapper.writeValueAsString(DatosPrueba.registro())
                .replace("\"5512345678\"", "\"55-1234\"").replace("\"03100\"", "\"031\"");
        mvc.perform(post("/clientes").contentType(MediaType.APPLICATION_JSON).content(sinFormato))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores[*].campo").value(hasItem("contacto.telefonoMovil")))
                .andExpect(jsonPath("$.errores[*].campo").value(hasItem("domicilio.codigoPostal")));

        String sexoInvalido = objectMapper.writeValueAsString(DatosPrueba.registro()).replace("\"sexo\":\"H\"", "\"sexo\":\"Z\"");
        mvc.perform(post("/clientes").contentType(MediaType.APPLICATION_JSON).content(sexoInvalido))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.tipo").value("CUERPO_INVALIDO"))
                .andExpect(jsonPath("$.errores[0].campo").value("datosPersonales.sexo"));

        RegistroClienteRequest contrasenaDebil = new RegistroClienteRequest(DatosPrueba.registro().datosPersonales(),
                DatosPrueba.registro().contacto(), DatosPrueba.domicilio(), DatosPrueba.registro().informacionLaboral(), "debil");
        mvc.perform(json(post("/clientes"), contrasenaDebil))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.tipo").value("CONTRASENA_INVALIDA"))
                .andExpect(jsonPath("$.errores[*].mensaje").value(hasItem("Debe contener al menos un número")));
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM clientes", Integer.class)).isZero();
    }

    @Test
    void curpRfcYNumeroDeCuentaNoSeModifican() throws Exception {
        Integer clienteId = JsonPath.read(registrar(DatosPrueba.registro()), "$.cliente.id");
        String token = login(CORREO_A, DatosPrueba.PASSWORD);

        mvc.perform(conToken(patch("/clientes/" + clienteId), token).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"datosPersonales\":{\"curp\":\"" + CURP_B + "\"},\"numeroCuenta\":\"1234567897\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores[*].campo").value(hasItem("datosPersonales.curp")))
                .andExpect(jsonPath("$.errores[*].campo").value(hasItem("numeroCuenta")));

        mvc.perform(conToken(patch("/clientes/" + clienteId), token).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"domicilio\":{\"codigoPostal\":\"06600\"},\"informacionLaboral\":{\"ingresoMensual\":42000.50}}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.domicilio.codigoPostal").value("06600"))
                .andExpect(jsonPath("$.domicilio.calle").value("Av. Insurgentes Sur"))
                .andExpect(jsonPath("$.informacionLaboral.ingresoMensual").value(42000.50))
                .andExpect(jsonPath("$.datosPersonales.curp").value(CURP_A));
    }

    @Test
    void bajaLogicaInactivaUsuarioYCuentasYBloqueaElAcceso() throws Exception {
        String registro = registrar(DatosPrueba.registro());
        Integer clienteId = JsonPath.read(registro, "$.cliente.id");
        String numeroCuenta = JsonPath.read(registro, "$.cuenta.numeroCuenta");
        String token = login(CORREO_A, DatosPrueba.PASSWORD);

        mvc.perform(conToken(patch("/clientes/" + clienteId), token).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"activo\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activo").value(false))
                .andExpect(jsonPath("$.fechaBaja").isNotEmpty());

        assertThat(jdbcTemplate.queryForObject("SELECT estatus FROM cuentas WHERE numero_cuenta = ?", String.class, numeroCuenta))
                .isEqualTo("INACTIVA");
        assertThat(jdbcTemplate.queryForObject("SELECT activo FROM usuarios WHERE correo = ?", Boolean.class, CORREO_A)).isFalse();
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM clientes", Integer.class))
                .as("la baja es lógica: el registro sigue en la base").isEqualTo(1);

        mvc.perform(conToken(get("/clientes/" + clienteId), token))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.tipo").value("USUARIO_INACTIVO"));
        mvc.perform(json(post("/auth/login"), new LoginRequest(CORREO_A, DatosPrueba.PASSWORD)))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.tipo").value("USUARIO_INACTIVO"));
    }

    @Test
    void reglasDeCuentas() throws Exception {
        String registro = registrar(DatosPrueba.registro());
        Integer clienteId = JsonPath.read(registro, "$.cliente.id");
        String token = login(CORREO_A, DatosPrueba.PASSWORD);

        String nueva = mvc.perform(conToken(post("/cuentas"), token).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"clienteId\":" + clienteId + "}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.estatus").value("ACTIVA"))
                .andReturn().getResponse().getContentAsString();
        String numero = JsonPath.read(nueva, "$.numeroCuenta");

        mvc.perform(conToken(post("/cuentas"), token).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"clienteId\":" + clienteId + ",\"saldoInicial\":-5}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores[0].campo").value("saldoInicial"));
        mvc.perform(conToken(patch("/cuentas/" + numero), token).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"estatus\":\"CANCELADA\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.estatus").value("CANCELADA"));
        mvc.perform(conToken(patch("/cuentas/" + numero), token).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"estatus\":\"ACTIVA\"}"))
                .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.tipo").value("OPERACION_NO_PERMITIDA"));
        mvc.perform(conToken(get("/cuentas").param("estatus", "OTRO"), token))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errores[0].campo").value("estatus"));
        mvc.perform(conToken(get("/cuentas/123"), token))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errores[0].campo").value("numeroCuenta"));
        mvc.perform(conToken(get("/cuentas/0000000000"), token))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.tipo").value("CUENTA_NO_ENCONTRADA"));
        mvc.perform(conToken(put("/usuarios/agregar"), token).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"clienteId\":" + clienteId + ",\"password\":\"Segura#2024\"}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.tipo").value("USUARIO_YA_REGISTRADO"));
    }

    @Test
    void loginConCredencialesIncorrectas() throws Exception {
        registrar(DatosPrueba.registro());

        mvc.perform(json(post("/auth/login"), new LoginRequest(CORREO_A, "Otra#2024")))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.tipo").value("CREDENCIALES_INVALIDAS"));
        mvc.perform(json(post("/auth/login"), new LoginRequest("nadie@correo.com", "Otra#2024")))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.mensaje").value("Correo o contraseña incorrectos"));
    }

    @Test
    void cabecerasDeSeguridadYRutasPublicas() throws Exception {
        mvc.perform(get("/actuator/health/liveness"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Security-Policy", containsString("default-src 'self'")))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(header().doesNotExist("X-XSS-Protection"));
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"));
        mvc.perform(get("/ruta/que/no/existe")).andExpect(status().isUnauthorized());
    }

    @Test
    void swaggerMuestraOpcionalesTodosLosFiltrosDeGetClientes() throws Exception {
        // Springdoc junta en una sola operación los cinco GET /clientes (lista y búsquedas por clave única).
        // Si alguno de sus parámetros queda obligatorio, Swagger UI no deja ejecutar la consulta de la lista.
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/clientes'].get.parameters[?(@.required == true)]").isEmpty())
                .andExpect(jsonPath("$.paths['/clientes'].get.parameters[*].name",
                        hasItems("curp", "rfc", "correo", "numeroCuenta", "nombre", "activo", "fechaDesde")));
    }

    private String registrar(RegistroClienteRequest request) throws Exception {
        return mvc.perform(json(post("/clientes"), request))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
    }

    private String login(String correo, String password) throws Exception {
        String respuesta = mvc.perform(json(post("/auth/login"), new LoginRequest(correo, password)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tipo").value("Bearer"))
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(respuesta, "$.token");
    }

    private MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder peticion, Object cuerpo) throws Exception {
        return peticion.contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(cuerpo));
    }

    private static MockHttpServletRequestBuilder conToken(MockHttpServletRequestBuilder peticion, String token) {
        return peticion.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
    }
}
