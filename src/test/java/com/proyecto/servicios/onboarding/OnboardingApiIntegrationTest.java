package com.proyecto.servicios.onboarding;

import com.jayway.jsonpath.JsonPath;
import com.proyecto.servicios.model.RespuestaApi;
import com.proyecto.servicios.model.onboarding.LoginRequest;
import com.proyecto.servicios.model.onboarding.RegistroClienteRequest;
import com.proyecto.servicios.service.InicializadorEjecutivo;
import com.proyecto.servicios.soporte.AutenticacionPrueba;
import com.proyecto.servicios.soporte.PruebaIntegracion;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.ResolvableType;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.matchesPattern;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Prueba de punta a punta sobre la aplicación completa: H2 con las migraciones Flyway reales,
 * Spring Security con JWT, validaciones y manejo global de errores. GestoPago se simula para no hacer
 * llamadas externas al arrancar (ver {@link PruebaIntegracion}).
 */
class OnboardingApiIntegrationTest extends PruebaIntegracion {

    private static final String CURP_A = "PELJ900515HDFRPN07";
    private static final String RFC_A = "PELJ900515AB1";
    private static final String CORREO_A = "juan.perez@correo.com";
    private static final String CURP_B = "GOMA850220MJCMRN04";
    private static final String RFC_B = "GOMA850220XY2";

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping handlerMapping;

    @Autowired
    private InicializadorEjecutivo inicializadorEjecutivo;

    @Test
    void registroCreaClienteCuentaActivaYUsuarioSinExponerLaContrasena() throws Exception {
        MvcResult resultado = mvc.perform(json(post("/clientes"), DatosPrueba.registro()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.codigo").value(0))
                .andExpect(jsonPath("$.mensaje").value("Cliente registrado con su cuenta bancaria y su usuario de acceso"))
                .andExpect(jsonPath("$.datos.cliente.datosPersonales.nombre").value("JOSE"))
                .andExpect(jsonPath("$.datos.cliente.datosPersonales.apellidoPaterno").value("PEREZ"))
                .andExpect(jsonPath("$.datos.cliente.activo").value(true))
                .andExpect(jsonPath("$.datos.cuenta.estatus").value("ACTIVA"))
                .andExpect(jsonPath("$.datos.cuenta.saldo").value(0.0))
                .andExpect(jsonPath("$.datos.cuenta.numeroCuenta").value(matchesPattern("\\d{10}")))
                .andExpect(jsonPath("$.datos.usuario.correo").value(CORREO_A))
                .andExpect(jsonPath("$.datos.usuario.activo").value(true))
                .andReturn();

        String cuerpo = resultado.getResponse().getContentAsString();
        assertThat(cuerpo).doesNotContain("password").doesNotContain(DatosPrueba.PASSWORD);
        String hash = jdbcTemplate.queryForObject("SELECT password FROM usuarios WHERE correo = ?", String.class, CORREO_A);
        assertThat(hash).startsWith("$2a$04$").hasSize(60);
    }

    @Test
    void consultaUnicaDeClientesConCriteriosCombinables() throws Exception {
        String registro = registrar(DatosPrueba.registro());
        Integer clienteId = JsonPath.read(registro, "$.datos.cliente.id");
        String numeroCuenta = JsonPath.read(registro, "$.datos.cuenta.numeroCuenta");
        String token = login(CORREO_A, DatosPrueba.PASSWORD);

        mvc.perform(cuerpo(post("/clientes/consulta"), "{}")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value(1))
                .andExpect(jsonPath("$.tipo").value("NO_AUTENTICADO"))
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"));
        mvc.perform(cuerpo(post("/clientes/consulta"), "{}").header(HttpHeaders.AUTHORIZATION, "Bearer token.invalido.x"))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.tipo").value("TOKEN_INVALIDO"));

        consultaConUnResultado("/clientes/consulta", "{}", token, clienteId);
        consultaConUnResultado("/clientes/consulta", "{\"id\":" + clienteId + "}", token, clienteId);
        consultaConUnResultado("/clientes/consulta", "{\"curp\":\"" + CURP_A.toLowerCase() + "\"}", token, clienteId);
        consultaConUnResultado("/clientes/consulta", "{\"rfc\":\"" + RFC_A + "\"}", token, clienteId);
        consultaConUnResultado("/clientes/consulta", "{\"correo\":\"Juan.Perez@Correo.com\"}", token, clienteId);
        consultaConUnResultado("/clientes/consulta", "{\"numeroCuenta\":\"" + numeroCuenta + "\"}", token, clienteId);
        consultaConUnResultado("/clientes/consulta", "{\"nombre\":\"josé\",\"apellidoPaterno\":\"perez\"}", token, clienteId);
        consultaConUnResultado("/clientes/consulta", "{\"activo\":true,\"fechaDesde\":\"" + LocalDate.now().minusDays(1)
                + "\",\"fechaHasta\":\"" + LocalDate.now().plusDays(1) + "\"}", token, clienteId);

        mvc.perform(conToken(cuerpo(post("/clientes/consulta"), "{\"curp\":\"" + CURP_A + "\",\"activo\":false}"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mensaje").value("No se encontraron registros con los criterios indicados"))
                .andExpect(jsonPath("$.datos.totalElementos").value(0));
        mvc.perform(conToken(cuerpo(post("/clientes/consulta"), "{\"curp\":\"ABC\",\"tamanio\":500}"), token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.tipo").value("ERROR_VALIDACION"))
                .andExpect(jsonPath("$.errores[*].campo").value(hasItem("curp")))
                .andExpect(jsonPath("$.errores[*].campo").value(hasItem("tamanio")));
        mvc.perform(conToken(cuerpo(post("/clientes/consulta"),
                        "{\"fechaDesde\":\"2026-12-31\",\"fechaHasta\":\"2026-01-01\"}"), token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje").value("La fecha inicial no puede ser posterior a la fecha final"));
    }

    @Test
    void consultasDeCuentasYUsuariosConCriteriosCombinables() throws Exception {
        String registro = registrar(DatosPrueba.registro());
        Integer clienteId = JsonPath.read(registro, "$.datos.cliente.id");
        String numeroCuenta = JsonPath.read(registro, "$.datos.cuenta.numeroCuenta");
        String token = login(CORREO_A, DatosPrueba.PASSWORD);

        mvc.perform(conToken(cuerpo(post("/cuentas/consulta"), "{\"numeroCuenta\":\"" + numeroCuenta + "\"}"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mensaje").value("Se encontró 1 registro"))
                .andExpect(jsonPath("$.datos.contenido[0].clienteId").value(clienteId))
                .andExpect(jsonPath("$.datos.contenido[0].saldo").value(0.0));
        mvc.perform(conToken(cuerpo(post("/cuentas/consulta"), "{\"clienteId\":" + clienteId + ",\"estatus\":\"ACTIVA\"}"), token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.datos.totalElementos").value(1));
        mvc.perform(conToken(cuerpo(post("/cuentas/consulta"), "{\"estatus\":\"OTRO\"}"), token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores[0].campo").value("estatus"))
                .andExpect(jsonPath("$.errores[0].mensaje").value(containsString("ACTIVA")));
        mvc.perform(conToken(cuerpo(post("/cuentas/consulta"), "{\"numeroCuenta\":\"123\"}"), token))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errores[0].campo").value("numeroCuenta"));

        mvc.perform(conToken(cuerpo(post("/usuarios/consulta"), "{\"correo\":\"" + CORREO_A + "\",\"activo\":true}"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.datos.contenido[0].clienteId").value(clienteId))
                .andExpect(jsonPath("$.datos.contenido[0].password").doesNotExist());
    }

    @Test
    void peticionesMalFormadasYCamposQueControlaElServidor() throws Exception {
        Integer clienteId = JsonPath.read(registrar(DatosPrueba.registro()), "$.datos.cliente.id");
        String token = login(CORREO_A, DatosPrueba.PASSWORD);

        mvc.perform(conToken(post("/clientes/consulta").contentType(MediaType.APPLICATION_JSON), token))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.tipo").value("CUERPO_REQUERIDO"));
        mvc.perform(conToken(cuerpo(post("/clientes/consulta"), "{\"curp\":"), token))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.tipo").value("CUERPO_INVALIDO"));
        mvc.perform(conToken(cuerpo(post("/clientes/consulta"), "{\"apellido\":\"perez\"}"), token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.tipo").value("CAMPO_NO_PERMITIDO"))
                .andExpect(jsonPath("$.errores[0].campo").value("apellido"));
        mvc.perform(conToken(cuerpo(patch("/clientes"), "{\"id\":" + clienteId + ",\"fechaRegistro\":\"2020-01-01T00:00:00Z\"}"), token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.tipo").value("CAMPO_NO_PERMITIDO"))
                .andExpect(jsonPath("$.errores[0].campo").value("fechaRegistro"));
        mvc.perform(conToken(post("/clientes/consulta").contentType(MediaType.TEXT_PLAIN).content("curp"), token))
                .andExpect(status().isUnsupportedMediaType()).andExpect(jsonPath("$.tipo").value("FORMATO_NO_SOPORTADO"));
        mvc.perform(conToken(get("/clientes"), token))
                .andExpect(status().isMethodNotAllowed()).andExpect(jsonPath("$.tipo").value("METODO_NO_PERMITIDO"));
        mvc.perform(conToken(get("/clientes/" + clienteId), token))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.tipo").value("RUTA_NO_ENCONTRADA"));
    }

    @Test
    void unicidadDeCurpRfcYCorreo() throws Exception {
        registrar(DatosPrueba.registro());

        mvc.perform(json(post("/clientes"), DatosPrueba.registro()))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.tipo").value("CLIENTE_YA_REGISTRADO"));
        // CURP y RFC alternos con la misma fecha de nacimiento, para que solo choque el dato repetido.
        mvc.perform(json(post("/clientes"), DatosPrueba.registro(CURP_A, "PELJ900515XY9", "otro@correo.com", LocalDate.of(1990, 5, 15))))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.tipo").value("CURP_DUPLICADA"));
        mvc.perform(json(post("/clientes"), DatosPrueba.registro("PELJ900515HJCRPN03", RFC_A, "otro@correo.com", LocalDate.of(1990, 5, 15))))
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
                .andExpect(jsonPath("$.codigo").value(1))
                .andExpect(jsonPath("$.tipo").value("ERROR_VALIDACION"))
                .andExpect(jsonPath("$.errores[*].campo").value(hasItem("datosPersonales.fechaNacimiento")));

        String sinFormato = objectMapper.writeValueAsString(DatosPrueba.registro())
                .replace("\"5512345678\"", "\"55-1234\"").replace("\"03100\"", "\"031\"");
        mvc.perform(cuerpo(post("/clientes"), sinFormato))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores[*].campo").value(hasItem("contacto.telefonoMovil")))
                .andExpect(jsonPath("$.errores[*].campo").value(hasItem("domicilio.codigoPostal")));

        String sexoInvalido = objectMapper.writeValueAsString(DatosPrueba.registro()).replace("\"sexo\":\"H\"", "\"sexo\":\"Z\"");
        mvc.perform(cuerpo(post("/clientes"), sexoInvalido))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.tipo").value("ERROR_VALIDACION"))
                .andExpect(jsonPath("$.errores[0].campo").value("datosPersonales.sexo"));

        RegistroClienteRequest contrasenaDebil = new RegistroClienteRequest(DatosPrueba.registro().datosPersonales(),
                DatosPrueba.registro().contacto(), DatosPrueba.domicilio(), DatosPrueba.registro().informacionLaboral(), "debil");
        mvc.perform(json(post("/clientes"), contrasenaDebil))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.tipo").value("CONTRASENA_INVALIDA"))
                .andExpect(jsonPath("$.errores[*].mensaje").value(hasItem("Debe contener al menos un número")));
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM clientes", Integer.class)).isZero();
    }

    /** La coherencia de CURP y RFC se reporta en su campo, como cualquier otra validación del registro. */
    @Test
    void registroConCurpQueNoCoincideConFechaYSexoSeRechazaEnElCampoCurp() throws Exception {
        mvc.perform(json(post("/clientes"), DatosPrueba.registro(CURP_B, RFC_A, CORREO_A, LocalDate.of(1990, 5, 15))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores[*].campo").value(hasItem("datosPersonales.curp")))
                .andExpect(jsonPath("$.errores[*].mensaje").value(hasItem("no coincide con la fecha de nacimiento")));
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM clientes", Integer.class)).isZero();
    }

    @Test
    void actualizacionParcialConElIdEnElCuerpoYCamposInmutables() throws Exception {
        Integer clienteId = JsonPath.read(registrar(DatosPrueba.registro()), "$.datos.cliente.id");
        String token = login(CORREO_A, DatosPrueba.PASSWORD);

        mvc.perform(conToken(cuerpo(patch("/clientes"),
                        "{\"id\":" + clienteId + ",\"datosPersonales\":{\"curp\":\"" + CURP_B + "\"},\"numeroCuenta\":\"1234567897\"}"), token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores[*].campo").value(hasItem("datosPersonales.curp")))
                .andExpect(jsonPath("$.errores[*].campo").value(hasItem("numeroCuenta")));
        mvc.perform(conToken(cuerpo(patch("/clientes"), "{\"activo\":false}"), token))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errores[0].campo").value("id"));
        mvc.perform(conToken(cuerpo(patch("/clientes"), "{\"id\":999999,\"activo\":false}"), loginEjecutivo()))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.tipo").value("CLIENTE_NO_ENCONTRADO"));

        mvc.perform(conToken(cuerpo(patch("/clientes"), "{\"id\":" + clienteId
                        + ",\"domicilio\":{\"codigoPostal\":\"06600\"},\"informacionLaboral\":{\"ingresoMensual\":42000.50}}"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mensaje").value("Cliente actualizado"))
                .andExpect(jsonPath("$.datos.domicilio.codigoPostal").value("06600"))
                .andExpect(jsonPath("$.datos.domicilio.calle").value("Av. Insurgentes Sur"))
                .andExpect(jsonPath("$.datos.informacionLaboral.ingresoMensual").value(42000.50))
                .andExpect(jsonPath("$.datos.datosPersonales.curp").value(CURP_A));
    }

    @Test
    void bajaLogicaInactivaUsuarioYCuentasYBloqueaElAcceso() throws Exception {
        String registro = registrar(DatosPrueba.registro());
        Integer clienteId = JsonPath.read(registro, "$.datos.cliente.id");
        String numeroCuenta = JsonPath.read(registro, "$.datos.cuenta.numeroCuenta");
        String token = login(CORREO_A, DatosPrueba.PASSWORD);

        mvc.perform(conToken(cuerpo(patch("/clientes"), "{\"id\":" + clienteId + ",\"activo\":false}"), loginEjecutivo()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.datos.activo").value(false))
                .andExpect(jsonPath("$.datos.fechaBaja").isNotEmpty());

        assertThat(jdbcTemplate.queryForObject("SELECT estatus FROM cuentas WHERE numero_cuenta = ?", String.class, numeroCuenta))
                .isEqualTo("INACTIVA");
        assertThat(jdbcTemplate.queryForObject("SELECT activo FROM usuarios WHERE correo = ?", Boolean.class, CORREO_A)).isFalse();
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM clientes", Integer.class))
                .as("la baja es lógica: el registro sigue en la base").isEqualTo(1);

        mvc.perform(conToken(cuerpo(post("/clientes/consulta"), "{}"), token))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.tipo").value("USUARIO_INACTIVO"));
        mvc.perform(json(post("/auth/login"), new LoginRequest(CORREO_A, DatosPrueba.PASSWORD)))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.tipo").value("USUARIO_INACTIVO"));
    }

    @Test
    void reglasDeCuentas() throws Exception {
        Integer clienteId = JsonPath.read(registrar(DatosPrueba.registro()), "$.datos.cliente.id");
        String token = loginEjecutivo();

        String nueva = mvc.perform(conToken(cuerpo(post("/cuentas"), "{\"clienteId\":" + clienteId + "}"), token))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.mensaje").value("Cuenta creada"))
                .andExpect(jsonPath("$.datos.estatus").value("ACTIVA"))
                .andReturn().getResponse().getContentAsString();
        String numero = JsonPath.read(nueva, "$.datos.numeroCuenta");

        mvc.perform(conToken(cuerpo(post("/cuentas"), "{\"clienteId\":" + clienteId + ",\"saldoInicial\":-5}"), token))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errores[0].campo").value("saldoInicial"));
        mvc.perform(conToken(cuerpo(patch("/cuentas"), "{\"numeroCuenta\":\"" + numero + "\",\"estatus\":\"ACTIVA\",\"saldo\":1000}"), token))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errores[0].campo").value("saldo"));
        mvc.perform(conToken(cuerpo(patch("/cuentas"), "{\"numeroCuenta\":\"" + numero + "\",\"estatus\":\"CANCELADA\"}"), token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.datos.estatus").value("CANCELADA"));
        mvc.perform(conToken(cuerpo(patch("/cuentas"), "{\"numeroCuenta\":\"" + numero + "\",\"estatus\":\"ACTIVA\"}"), token))
                .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.tipo").value("OPERACION_NO_PERMITIDA"));
        mvc.perform(conToken(cuerpo(patch("/cuentas"), "{\"numeroCuenta\":\"0000000000\",\"estatus\":\"BLOQUEADA\"}"), token))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.tipo").value("CUENTA_NO_ENCONTRADA"));
        mvc.perform(conToken(cuerpo(put("/usuarios/agregar"), "{\"clienteId\":" + clienteId + ",\"password\":\"Segura#2024\"}"), token))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.tipo").value("USUARIO_YA_REGISTRADO"));
    }

    @Test
    void personasAltaConsultaActualizacionYEliminacion() throws Exception {
        String token = loginEjecutivo();

        String alta = mvc.perform(conToken(cuerpo(post("/personas"),
                        "{\"nombre\":\"María\",\"apellidoPaterno\":\"Hernández\",\"apellidoMaterno\":\"Ruiz\"}"), token))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.mensaje").value("Persona registrada"))
                .andExpect(jsonPath("$.datos.nombre").value("MARIA"))
                .andExpect(jsonPath("$.datos.fechaRegistro").isNotEmpty())
                .andReturn().getResponse().getContentAsString();
        Integer personaId = JsonPath.read(alta, "$.datos.id");

        mvc.perform(conToken(cuerpo(post("/personas"), "{\"nombre\":\"M4ria\"}"), token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores[*].campo").value(hasItem("nombre")))
                .andExpect(jsonPath("$.errores[*].campo").value(hasItem("apellidoPaterno")));
        consultaConUnResultado("/personas/consulta", "{\"nombre\":\"maria\",\"apellidoPaterno\":\"hernandez\"}", token, personaId);
        mvc.perform(conToken(cuerpo(patch("/personas"), "{\"id\":" + personaId + ",\"apellidoMaterno\":\"\"}"), token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.datos.apellidoMaterno").doesNotExist());
        mvc.perform(conToken(cuerpo(delete("/personas"), "{\"id\":" + personaId + "}"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mensaje").value("Persona eliminada"))
                .andExpect(jsonPath("$.datos.id").value(personaId));
        mvc.perform(conToken(cuerpo(delete("/personas"), "{\"id\":" + personaId + "}"), token))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.tipo").value("PERSONA_NO_ENCONTRADA"));
    }

    /**
     * Un CLIENTE solo ve y modifica lo suyo y no administra cuentas, usuarios ni personas; un EJECUTIVO
     * administra a todos pero no paga servicios.
     */
    @Test
    void permisosPorRolClienteYEjecutivo() throws Exception {
        String registroA = registrar(DatosPrueba.registro());
        Integer clienteA = JsonPath.read(registroA, "$.datos.cliente.id");
        String cuentaA = JsonPath.read(registroA, "$.datos.cuenta.numeroCuenta");
        String registroB = registrar(DatosPrueba.registro(CURP_B, RFC_B, "ana.gomez@correo.com", LocalDate.of(1985, 2, 20)));
        Integer clienteB = JsonPath.read(registroB, "$.datos.cliente.id");
        String cuentaB = JsonPath.read(registroB, "$.datos.cuenta.numeroCuenta");
        String tokenA = login(CORREO_A, DatosPrueba.PASSWORD);

        // Consultas: el cliente solo se ve a sí mismo, aunque pida explícitamente a otro.
        consultaConUnResultado("/clientes/consulta", "{}", tokenA, clienteA);
        sinResultados("/clientes/consulta", "{\"id\":" + clienteB + "}", tokenA);
        sinResultados("/clientes/consulta", "{\"curp\":\"" + CURP_B + "\"}", tokenA);
        sinResultados("/cuentas/consulta", "{\"numeroCuenta\":\"" + cuentaB + "\"}", tokenA);
        sinResultados("/usuarios/consulta", "{\"clienteId\":" + clienteB + "}", tokenA);
        mvc.perform(conToken(cuerpo(post("/cuentas/consulta"), "{}"), tokenA))
                .andExpect(status().isOk()).andExpect(jsonPath("$.datos.totalElementos").value(1))
                .andExpect(jsonPath("$.datos.contenido[0].numeroCuenta").value(cuentaA));

        // Modificaciones: solo sus datos, sin baja lógica ni operaciones de administración.
        mvc.perform(conToken(cuerpo(patch("/clientes"), "{\"id\":" + clienteB + ",\"contacto\":{\"telefonoAlternativo\":\"5511112222\"}}"), tokenA))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.tipo").value("OPERACION_NO_AUTORIZADA"));
        mvc.perform(conToken(cuerpo(patch("/clientes"), "{\"id\":" + clienteA + ",\"activo\":false}"), tokenA))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.tipo").value("OPERACION_NO_AUTORIZADA"));
        mvc.perform(conToken(cuerpo(post("/cuentas"), "{\"clienteId\":" + clienteA + ",\"saldoInicial\":1000000}"), tokenA))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.tipo").value("ACCESO_DENEGADO"));
        mvc.perform(conToken(cuerpo(patch("/cuentas"), "{\"numeroCuenta\":\"" + cuentaB + "\",\"estatus\":\"BLOQUEADA\"}"), tokenA))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.tipo").value("ACCESO_DENEGADO"));
        mvc.perform(conToken(cuerpo(put("/usuarios/agregar"), "{\"clienteId\":" + clienteB + ",\"password\":\"Segura#2024\"}"), tokenA))
                .andExpect(status().isForbidden());
        mvc.perform(conToken(cuerpo(post("/personas/consulta"), "{}"), tokenA)).andExpect(status().isForbidden());
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM cuentas", Integer.class)).isEqualTo(2);
        assertThat(jdbcTemplate.queryForObject("SELECT estatus FROM cuentas WHERE numero_cuenta = ?", String.class, cuentaB))
                .isEqualTo("ACTIVA");

        // El ejecutivo ve y administra a todos, pero no paga.
        String respuestaLogin = AutenticacionPrueba.respuestaInicioSesion(mvc, objectMapper, buzon,
                new LoginRequest(CORREO_EJECUTIVO, PASSWORD_EJECUTIVO));
        assertThat((String) JsonPath.read(respuestaLogin, "$.datos.usuario.rol")).isEqualTo("EJECUTIVO");
        assertThat(JsonPath.<Object>read(respuestaLogin, "$.datos.usuario")).asString().doesNotContain("clienteId");
        String tokenEjecutivo = JsonPath.read(respuestaLogin, "$.datos.token");
        mvc.perform(conToken(cuerpo(post("/clientes/consulta"), "{}"), tokenEjecutivo))
                .andExpect(status().isOk()).andExpect(jsonPath("$.datos.totalElementos").value(2));
        mvc.perform(conToken(cuerpo(patch("/cuentas"), "{\"numeroCuenta\":\"" + cuentaB + "\",\"estatus\":\"BLOQUEADA\"}"), tokenEjecutivo))
                .andExpect(status().isOk()).andExpect(jsonPath("$.datos.estatus").value("BLOQUEADA"));
        mvc.perform(conToken(cuerpo(post("/pagos/consulta"), "{}"), tokenEjecutivo))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.tipo").value("ACCESO_DENEGADO"));

        // El registro público siempre crea clientes, y un ejecutivo no se puede crear desde la API.
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM usuarios WHERE rol = 'EJECUTIVO'", Integer.class)).isEqualTo(1);
        assertThat(inicializadorEjecutivo.crearSiFalta()).as("idempotente: ya existe").isFalse();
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
    void catalogosDePaisesYEstadosSonPublicos() throws Exception {
        mvc.perform(post("/catalogos/paises/consulta"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.codigo").value(0))
                .andExpect(jsonPath("$.datos[0].codigo").value("MX"))
                .andExpect(jsonPath("$.datos[0].nombre").value("México"));
        mvc.perform(post("/catalogos/estados/consulta"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.datos.length()").value(32))
                .andExpect(jsonPath("$.datos[8].codigoCurp").value("DF"));
    }

    @Test
    void consultaDeCodigoPostalEsPublicaYDistingueNoEncontradoDeNoDisponible() throws Exception {
        mvc.perform(cuerpo(post("/catalogos/codigos-postales/consulta"), "{\"codigoPostal\": \"99999\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.tipo").value("CODIGO_POSTAL_NO_ENCONTRADO"));
        mvc.perform(cuerpo(post("/catalogos/codigos-postales/consulta"), "{\"codigoPostal\": \"123\"}"))
                .andExpect(status().isBadRequest());

        when(codigoPostalRepository.findById("99001")).thenThrow(new DataAccessResourceFailureException("sin conexión"));
        mvc.perform(cuerpo(post("/catalogos/codigos-postales/consulta"), "{\"codigoPostal\": \"99001\"}"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.tipo").value("CATALOGO_NO_DISPONIBLE"))
                .andExpect(jsonPath("$.mensaje").value("No pudimos consultar los códigos postales; intenta más tarde"));
    }

    @Test
    void sincronizarCatalogoRequiereEjecutivo() throws Exception {
        mvc.perform(post("/productos/gestopago/sincronizar")).andExpect(status().isUnauthorized());

        registrar(DatosPrueba.registro());
        String token = login(CORREO_A, DatosPrueba.PASSWORD);
        mvc.perform(conToken(post("/productos/gestopago/sincronizar"), token)).andExpect(status().isForbidden());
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

    /** Un front web en otro origen necesita el preflight de CORS para todos los métodos, DELETE incluido. */
    @Test
    void corsPermiteAlFrontConfiguradoTodosLosMetodosYNadaAOtrosOrigenes() throws Exception {
        mvc.perform(options("/personas")
                        .header(HttpHeaders.ORIGIN, "https://front.ejemplo.test")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "DELETE")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "authorization,content-type"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "https://front.ejemplo.test"))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_METHODS, containsString("DELETE")));
        mvc.perform(post("/auth/login").header(HttpHeaders.ORIGIN, "https://front.ejemplo.test")
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_EXPOSE_HEADERS, containsString(HttpHeaders.RETRY_AFTER)));
        mvc.perform(options("/personas")
                        .header(HttpHeaders.ORIGIN, "https://otro-sitio.test")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "DELETE"))
                .andExpect(status().isForbidden());
    }

    /**
     * Reglas del proyecto verificadas sobre todos los endpoints propios: no reciben datos con
     * {@code @PathVariable} ni {@code @RequestParam}, todo DTO llega con {@code @Valid @RequestBody} y
     * toda respuesta usa la estructura uniforme {@link RespuestaApi}.
     */
    @Test
    void ningunEndpointUsaPathVariableNiRequestParamYTodosRespondenConLaEstructuraUniforme() {
        List<String> incumplimientos = new ArrayList<>();
        List<String> revisados = new ArrayList<>();
        for (Map.Entry<?, HandlerMethod> entrada : handlerMapping.getHandlerMethods().entrySet()) {
            HandlerMethod metodo = entrada.getValue();
            if (!metodo.getBeanType().getPackageName().startsWith("com.proyecto.servicios")) {
                continue;
            }
            String nombre = metodo.getBeanType().getSimpleName() + "." + metodo.getMethod().getName();
            revisados.add(nombre);
            for (var parametro : metodo.getMethodParameters()) {
                if (parametro.hasParameterAnnotation(PathVariable.class) || parametro.hasParameterAnnotation(RequestParam.class)) {
                    incumplimientos.add(nombre + " recibe datos por la ruta o la URL");
                }
                if (parametro.hasParameterAnnotation(RequestBody.class)
                        && !parametro.hasParameterAnnotation(jakarta.validation.Valid.class)) {
                    incumplimientos.add(nombre + " recibe un DTO sin @Valid");
                }
            }
            ResolvableType respuesta = ResolvableType.forMethodReturnType(metodo.getMethod());
            if (respuesta.toClass() != ResponseEntity.class
                    || respuesta.getGeneric(0).toClass() != RespuestaApi.class) {
                incumplimientos.add(nombre + " no responde ResponseEntity<RespuestaApi<...>>");
            }
        }
        assertThat(revisados).as("endpoints propios revisados").hasSize(37)
                .contains("ClienteController.consultar", "PersonaController.eliminar", "ProductoController.consultarProductos",
                        "PagoServicioController.pagar", "PagoServicioController.consultar", "PagoServicioController.verificar");
        assertThat(incumplimientos).isEmpty();
    }

    private void consultaConUnResultado(String ruta, String criterios, String token, Integer idEsperado) throws Exception {
        mvc.perform(conToken(cuerpo(post(ruta), criterios), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.codigo").value(0))
                .andExpect(jsonPath("$.mensaje").value("Se encontró 1 registro"))
                .andExpect(jsonPath("$.datos.totalElementos").value(1))
                .andExpect(jsonPath("$.datos.contenido[0].id").value(idEsperado));
    }

    private void sinResultados(String ruta, String criterios, String token) throws Exception {
        mvc.perform(conToken(cuerpo(post(ruta), criterios), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.datos.totalElementos").value(0));
    }

    private String loginEjecutivo() throws Exception {
        return login(CORREO_EJECUTIVO, PASSWORD_EJECUTIVO);
    }

    private String registrar(RegistroClienteRequest request) throws Exception {
        return mvc.perform(json(post("/clientes"), request))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
    }

    private String login(String correo, String password) throws Exception {
        String respuesta = AutenticacionPrueba.respuestaInicioSesion(mvc, objectMapper, buzon,
                new LoginRequest(correo, password));
        assertThat((Integer) JsonPath.read(respuesta, "$.codigo")).isZero();
        assertThat((String) JsonPath.read(respuesta, "$.datos.tipo")).isEqualTo("Bearer");
        return JsonPath.read(respuesta, "$.datos.token");
    }
}
