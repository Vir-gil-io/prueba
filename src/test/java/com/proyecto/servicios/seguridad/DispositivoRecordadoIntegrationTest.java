package com.proyecto.servicios.seguridad;

import com.jayway.jsonpath.JsonPath;
import com.proyecto.servicios.enums.MetodoSegundoFactor;
import com.proyecto.servicios.enums.Plataforma;
import com.proyecto.servicios.model.onboarding.LoginRequest;
import com.proyecto.servicios.model.seguridad.CambioContrasenaRequest;
import com.proyecto.servicios.model.seguridad.DesafioRequest;
import com.proyecto.servicios.model.seguridad.SegundoFactorRequest;
import com.proyecto.servicios.onboarding.DatosPrueba;
import com.proyecto.servicios.soporte.AutenticacionPrueba;
import com.proyecto.servicios.soporte.PruebaIntegracion;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.OffsetDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.emptyString;
import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.lessThanOrEqualTo;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** El cliente que verificó hoy con un código vuelve a entrar desde el mismo dispositivo solo con su contraseña. */
class DispositivoRecordadoIntegrationTest extends PruebaIntegracion {

    private static final String NUEVA = "Nueva#Clave2026";

    @BeforeEach
    void registrar() throws Exception {
        registrarCliente(DatosPrueba.registro());
        buzon.limpiar();
    }

    @Test
    void verificarConRecordarDevuelveLlaveYElSegundoIngresoEntraSinCodigoNiCorreo() throws Exception {
        String respuesta = ingresarConCodigo(Plataforma.WEB, true)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.datos.token").isNotEmpty())
                .andExpect(jsonPath("$.datos.dispositivo.llave", not(emptyString())))
                .andExpect(jsonPath("$.datos.dispositivo.venceEn", allOf(greaterThan(0), lessThanOrEqualTo(86_400))))
                .andReturn().getResponse().getContentAsString();
        String llave = JsonPath.read(respuesta, "$.datos.dispositivo.llave");
        String token = JsonPath.read(respuesta, "$.datos.token");
        assertThat(jdbcTemplate.queryForObject("SELECT hash_llave FROM dispositivos_recordados", String.class))
                .hasSize(64).isNotEqualTo(llave);
        mvc.perform(conToken(post("/auth/sesion/cierre"), token)).andExpect(status().isOk());
        buzon.limpiar();
        int avisos = avisosDeAcceso();
        int envios = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM envios_codigo_correo", Integer.class);

        String desafio = desafio(Plataforma.WEB);
        conLlave(desafio, llave)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.datos.token").isNotEmpty())
                .andExpect(jsonPath("$.datos.dispositivo").doesNotExist());

        assertThat(buzon.mensajesPara(DatosPrueba.CORREO)).isEmpty();
        assertThat(avisosDeAcceso()).isEqualTo(avisos);
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM envios_codigo_correo", Integer.class))
                .isEqualTo(envios);
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM dispositivos_recordados", Integer.class))
                .isEqualTo(1);
    }

    @Test
    void sinRecordarNoSeGuardaNingunaLlave() throws Exception {
        ingresarConCodigo(Plataforma.WEB, false)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.datos.dispositivo").doesNotExist());

        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM dispositivos_recordados", Integer.class)).isZero();
    }

    @Test
    void laLlaveDeWebNoSirveEnMovilYNoGastaIntentos() throws Exception {
        String llave = llaveRecordada(Plataforma.WEB);

        String desafio = desafio(Plataforma.MOVIL);
        conLlave(desafio, llave)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.codigo").value(1))
                .andExpect(jsonPath("$.tipo").value("DISPOSITIVO_NO_RECORDADO"))
                .andExpect(jsonPath("$.mensaje")
                        .value("Este dispositivo ya no está recordado. Confirma tu identidad con un código."));

        assertThat(jdbcTemplate.queryForObject(
                "SELECT intentos_fallidos FROM desafios_autenticacion WHERE id = ?", Integer.class, desafio)).isZero();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT estatus FROM desafios_autenticacion WHERE id = ?", String.class, desafio)).isEqualTo("PENDIENTE");
    }

    @Test
    void conOtraSesionAbiertaLaLlaveLlevaAl409YElReemplazoEntra() throws Exception {
        String llave = llaveRecordada(Plataforma.WEB);
        String tokenMovil = AutenticacionPrueba.iniciarSesion(mvc, objectMapper, buzon,
                new LoginRequest(DatosPrueba.CORREO, DatosPrueba.PASSWORD, Plataforma.MOVIL, "Pixel 8"));

        String desafio = desafio(Plataforma.WEB);
        conLlave(desafio, llave)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.tipo").value("SESION_ACTIVA"));
        mvc.perform(json(post("/auth/sesion/reemplazo"), new DesafioRequest(desafio)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.datos.token").isNotEmpty())
                .andExpect(jsonPath("$.datos.dispositivo").doesNotExist());

        mvc.perform(conToken(cuerpo(post("/clientes/consulta"), "{}"), tokenMovil)).andExpect(status().isUnauthorized());
    }

    @Test
    void cambiarLaContrasenaAnulaLaLlave() throws Exception {
        String respuesta = ingresarConCodigo(Plataforma.WEB, true).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String llave = JsonPath.read(respuesta, "$.datos.dispositivo.llave");
        String token = JsonPath.read(respuesta, "$.datos.token");

        mvc.perform(conToken(json(post("/auth/contrasena/cambio"), new CambioContrasenaRequest(DatosPrueba.PASSWORD,
                NUEVA)), token)).andExpect(status().isOk());

        conLlave(desafio(Plataforma.WEB, NUEVA), llave)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.tipo").value("DISPOSITIVO_NO_RECORDADO"));
    }

    @Test
    void trasLaMedianocheLaLlaveYaNoSirve() throws Exception {
        String llave = llaveRecordada(Plataforma.WEB);
        jdbcTemplate.update("UPDATE dispositivos_recordados SET vence = ?", OffsetDateTime.now().minusSeconds(1));

        conLlave(desafio(Plataforma.WEB), llave)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.tipo").value("DISPOSITIVO_NO_RECORDADO"));
    }

    @Test
    void elEjecutivoNoRecibeLlave() throws Exception {
        String desafio = JsonPath.read(exitoso(json(post("/auth/login"),
                new LoginRequest(CORREO_EJECUTIVO, PASSWORD_EJECUTIVO, Plataforma.WEB, "Edge en Windows"))),
                "$.datos.desafio");
        exitoso(json(post("/auth/segundo-factor/codigo-correo"), new DesafioRequest(desafio)));

        mvc.perform(json(post("/auth/segundo-factor"), new SegundoFactorRequest(desafio, MetodoSegundoFactor.CORREO,
                        buzon.ultimoCodigoPara(CORREO_EJECUTIVO), true)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.datos.dispositivo").doesNotExist());

        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM dispositivos_recordados", Integer.class)).isZero();
    }

    /** Primer ingreso del día: contraseña, código por correo y, si se pide, recordar el dispositivo. */
    private ResultActions ingresarConCodigo(Plataforma plataforma, boolean recordar) throws Exception {
        String desafio = desafio(plataforma);
        exitoso(json(post("/auth/segundo-factor/codigo-correo"), new DesafioRequest(desafio)));
        return mvc.perform(json(post("/auth/segundo-factor"), new SegundoFactorRequest(desafio,
                MetodoSegundoFactor.CORREO, buzon.ultimoCodigoPara(DatosPrueba.CORREO), recordar)));
    }

    private String llaveRecordada(Plataforma plataforma) throws Exception {
        String respuesta = ingresarConCodigo(plataforma, true).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(respuesta, "$.datos.dispositivo.llave");
    }

    private String desafio(Plataforma plataforma) throws Exception {
        return desafio(plataforma, DatosPrueba.PASSWORD);
    }

    private String desafio(Plataforma plataforma, String password) throws Exception {
        String descripcion = plataforma == Plataforma.WEB ? "Chrome en Windows" : "Pixel 8";
        return JsonPath.read(exitoso(json(post("/auth/login"),
                new LoginRequest(DatosPrueba.CORREO, password, plataforma, descripcion))), "$.datos.desafio");
    }

    private ResultActions conLlave(String desafio, String llave) throws Exception {
        return mvc.perform(json(post("/auth/segundo-factor"),
                new SegundoFactorRequest(desafio, MetodoSegundoFactor.DISPOSITIVO, llave)));
    }

    private String exitoso(MockHttpServletRequestBuilder peticion) throws Exception {
        return mvc.perform(peticion).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }

    private int avisosDeAcceso() {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM notificaciones_correo WHERE tipo = 'AVISO_ACCESO'",
                Integer.class);
    }
}
