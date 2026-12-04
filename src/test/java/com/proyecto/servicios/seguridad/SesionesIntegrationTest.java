package com.proyecto.servicios.seguridad;

import com.jayway.jsonpath.JsonPath;
import com.proyecto.servicios.onboarding.DatosPrueba;
import com.proyecto.servicios.soporte.PruebaIntegracion;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Sesión única respaldada por el servidor: reemplazo, cierre, expiración y baja del cliente. */
class SesionesIntegrationTest extends PruebaIntegracion {

    @Test
    void segundoLoginInvalidaElTokenAnterior() throws Exception {
        registrarCliente(DatosPrueba.registro());
        String primero = iniciarSesion(DatosPrueba.CORREO, DatosPrueba.PASSWORD);
        String segundo = iniciarSesion(DatosPrueba.CORREO, DatosPrueba.PASSWORD);

        mvc.perform(conToken(cuerpo(post("/clientes/consulta"), "{}"), primero))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.tipo").value("SESION_REEMPLAZADA"))
                .andExpect(jsonPath("$.mensaje").value("Tu sesión se cerró porque se inició sesión en otro dispositivo"));
        mvc.perform(conToken(cuerpo(post("/clientes/consulta"), "{}"), segundo))
                .andExpect(status().isOk());
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM sesiones WHERE usuario_id = ? AND estatus = 'ACTIVA'", Integer.class,
                usuarioIdDe(DatosPrueba.CORREO))).isEqualTo(1);
    }

    @Test
    void cierreInvalidaElToken() throws Exception {
        registrarCliente(DatosPrueba.registro());
        String token = iniciarSesion(DatosPrueba.CORREO, DatosPrueba.PASSWORD);

        mvc.perform(conToken(post("/auth/sesion/cierre"), token)).andExpect(status().isOk())
                .andExpect(jsonPath("$.codigo").value(0));

        mvc.perform(conToken(cuerpo(post("/clientes/consulta"), "{}"), token))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.tipo").value("SESION_CERRADA"));
    }

    @Test
    void consultaDeSesionNoCuentaComoActividad() throws Exception {
        registrarCliente(DatosPrueba.registro());
        String token = iniciarSesion(DatosPrueba.CORREO, DatosPrueba.PASSWORD);
        OffsetDateTime haceCinco = OffsetDateTime.now(ZoneOffset.UTC).minusMinutes(5).truncatedTo(ChronoUnit.SECONDS);
        jdbcTemplate.update("UPDATE sesiones SET ultimo_uso = ? WHERE usuario_id = ?", haceCinco,
                usuarioIdDe(DatosPrueba.CORREO));

        mvc.perform(conToken(post("/auth/sesion/consulta"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.datos.plataforma").value("WEB"))
                .andExpect(jsonPath("$.datos.sid").doesNotExist());

        assertThat(ultimoUso(DatosPrueba.CORREO).toInstant()).isEqualTo(haceCinco.toInstant());
        mvc.perform(conToken(cuerpo(post("/clientes/consulta"), "{}"), token)).andExpect(status().isOk());
        assertThat(ultimoUso(DatosPrueba.CORREO).toInstant()).isAfter(haceCinco.toInstant());
    }

    @Test
    void sesionInactivaResponde401SesionExpirada() throws Exception {
        registrarCliente(DatosPrueba.registro());
        String token = iniciarSesion(DatosPrueba.CORREO, DatosPrueba.PASSWORD);
        jdbcTemplate.update("UPDATE sesiones SET ultimo_uso = ? WHERE usuario_id = ?",
                OffsetDateTime.now(ZoneOffset.UTC).minusMinutes(16), usuarioIdDe(DatosPrueba.CORREO));

        mvc.perform(conToken(cuerpo(post("/clientes/consulta"), "{}"), token))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.tipo").value("SESION_EXPIRADA"));

        assertThat(jdbcTemplate.queryForObject("SELECT estatus FROM sesiones WHERE usuario_id = ?", String.class,
                usuarioIdDe(DatosPrueba.CORREO))).isEqualTo("EXPIRADA");
    }

    @Test
    void renovacionDevuelveOtroTokenDeLaMismaSesion() throws Exception {
        registrarCliente(DatosPrueba.registro());
        String token = iniciarSesion(DatosPrueba.CORREO, DatosPrueba.PASSWORD);

        String respuesta = mvc.perform(conToken(post("/auth/sesion/renovacion"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.datos.tipo").value("Bearer"))
                .andReturn().getResponse().getContentAsString();
        String renovado = JsonPath.read(respuesta, "$.datos.token");

        mvc.perform(conToken(cuerpo(post("/clientes/consulta"), "{}"), renovado)).andExpect(status().isOk());
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM sesiones WHERE usuario_id = ?", Integer.class,
                usuarioIdDe(DatosPrueba.CORREO))).isEqualTo(1);
    }

    @Test
    void bajaDelClienteCierraSusSesiones() throws Exception {
        String registro = registrarCliente(DatosPrueba.registro());
        Integer clienteId = JsonPath.read(registro, "$.datos.cliente.id");
        String tokenCliente = iniciarSesion(DatosPrueba.CORREO, DatosPrueba.PASSWORD);
        String tokenEjecutivo = iniciarSesionEjecutivo();

        mvc.perform(conToken(cuerpo(patch("/clientes"), "{\"id\":" + clienteId + ",\"activo\":false}"), tokenEjecutivo))
                .andExpect(status().isOk());

        assertThat(jdbcTemplate.queryForObject("SELECT estatus FROM sesiones WHERE usuario_id = ?", String.class,
                usuarioIdDe(DatosPrueba.CORREO))).isEqualTo("CERRADA");
        mvc.perform(conToken(cuerpo(post("/clientes/consulta"), "{}"), tokenCliente))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.tipo").value("USUARIO_INACTIVO"));
    }

    private OffsetDateTime ultimoUso(String correo) {
        return jdbcTemplate.queryForObject("SELECT ultimo_uso FROM sesiones WHERE usuario_id = ?",
                OffsetDateTime.class, usuarioIdDe(correo));
    }
}
