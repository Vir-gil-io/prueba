package com.proyecto.servicios.soporte;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.proyecto.servicios.client.GestoPagoAuthClient;
import com.proyecto.servicios.model.onboarding.RegistroClienteRequest;
import com.proyecto.servicios.repositorys.catalogo.CatalogoProductoRepository;
import com.proyecto.servicios.repositorys.catalogo.CodigoPostalRepository;
import com.proyecto.servicios.service.InicializadorEjecutivo;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Base de las pruebas de integración nuevas: todas comparten exactamente la misma configuración para
 * que Spring reutilice un solo contexto (H2 con las migraciones reales, seguridad completa y GestoPago
 * simulado). La bandeja de correo programada se apaga: las pruebas la procesan a mano, y los correos
 * llegan a {@link BuzonCorreoPrueba}. Los límites de envío de códigos se relajan para que cada prueba
 * pueda iniciar sesión las veces que necesite.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(CorreoPruebaConfig.class)
@TestPropertySource(properties = {
        "seguridad.jwt.secreto=clave-de-pruebas-de-integracion-32-bytes",
        "seguridad.bcrypt-costo=4",
        "seguridad.login.max-intentos=3",
        "onboarding.saldo-inicial=0.00",
        "seguridad.cors.origenes-permitidos=https://front.ejemplo.test",
        "seguridad.ejecutivo-inicial.correo=Ejecutivo@Banco.test",
        "seguridad.ejecutivo-inicial.password=Ejecutivo#2026",
        "correo.bandeja.habilitada=false",
        "seguridad.segundo-factor.max-envios-por-hora=1000",
        "seguridad.segundo-factor.espera-reenvio=0s"
})
public abstract class PruebaIntegracion {

    protected static final String CORREO_EJECUTIVO = "ejecutivo@banco.test";
    protected static final String PASSWORD_EJECUTIVO = "Ejecutivo#2026";

    @Autowired
    protected MockMvc mvc;
    @Autowired
    protected ObjectMapper objectMapper;
    @Autowired
    protected JdbcTemplate jdbcTemplate;
    @Autowired
    protected BuzonCorreoPrueba buzon;
    @Autowired
    private InicializadorEjecutivo inicializadorEjecutivo;

    @MockBean
    protected GestoPagoAuthClient gestoPagoAuthClient;
    /** MongoDB no se usa en estas pruebas: cada clase define el catálogo que necesita. */
    @MockBean
    protected CatalogoProductoRepository catalogoProductoRepository;
    @MockBean
    protected CodigoPostalRepository codigoPostalRepository;

    @BeforeEach
    void limpiarBase() {
        jdbcTemplate.update("DELETE FROM notificaciones_correo");
        jdbcTemplate.update("DELETE FROM bitacora_gestopago");
        jdbcTemplate.update("DELETE FROM movimientos_cuenta");
        jdbcTemplate.update("DELETE FROM pagos_servicio");
        jdbcTemplate.update("DELETE FROM usuarios WHERE cliente_id IS NOT NULL");
        jdbcTemplate.update("DELETE FROM cuentas");
        jdbcTemplate.update("DELETE FROM domicilios");
        jdbcTemplate.update("DELETE FROM clientes");
        jdbcTemplate.update("DELETE FROM personas");
        jdbcTemplate.update("DELETE FROM sesiones");
        jdbcTemplate.update("DELETE FROM envios_codigo_correo");
        jdbcTemplate.update("DELETE FROM desafios_autenticacion");
        inicializadorEjecutivo.crearSiFalta();
        buzon.limpiar();
    }

    /** Registra un cliente (público) y devuelve el cuerpo de la respuesta. */
    protected String registrarCliente(RegistroClienteRequest request) throws Exception {
        return mvc.perform(json(post("/clientes"), request))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
    }

    /** Inicia sesión con contraseña y código por correo (reemplaza la sesión activa si la hay) y devuelve el JWT. */
    protected String iniciarSesion(String correo, String password) throws Exception {
        return AutenticacionPrueba.iniciarSesion(mvc, objectMapper, buzon, correo, password);
    }

    protected String iniciarSesionEjecutivo() throws Exception {
        return iniciarSesion(CORREO_EJECUTIVO, PASSWORD_EJECUTIVO);
    }

    protected Integer usuarioIdDe(String correo) {
        return jdbcTemplate.queryForObject("SELECT id FROM usuarios WHERE correo = ?", Integer.class, correo);
    }

    protected MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder peticion, Object contenido)
            throws Exception {
        return cuerpo(peticion, objectMapper.writeValueAsString(contenido));
    }

    protected static MockHttpServletRequestBuilder cuerpo(MockHttpServletRequestBuilder peticion, String json) {
        return peticion.contentType(MediaType.APPLICATION_JSON).content(json);
    }

    protected static MockHttpServletRequestBuilder conToken(MockHttpServletRequestBuilder peticion, String token) {
        return peticion.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
    }
}
