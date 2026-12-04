package com.proyecto.servicios.seguridad;

import com.jayway.jsonpath.JsonPath;
import com.proyecto.servicios.enums.MetodoSegundoFactor;
import com.proyecto.servicios.model.onboarding.LoginRequest;
import com.proyecto.servicios.model.seguridad.CodigoTotpRequest;
import com.proyecto.servicios.model.seguridad.SegundoFactorRequest;
import com.proyecto.servicios.onboarding.DatosPrueba;
import com.proyecto.servicios.service.seguridad.Totp;
import com.proyecto.servicios.soporte.PruebaIntegracion;
import org.apache.commons.codec.binary.Base32;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** App autenticadora (TOTP), códigos de recuperación y reinicio del segundo factor por el ejecutivo. */
class TotpIntegrationTest extends PruebaIntegracion {

    private Integer clienteId;

    @BeforeEach
    void registrar() throws Exception {
        clienteId = JsonPath.read(registrarCliente(DatosPrueba.registro()), "$.datos.cliente.id");
    }

    @Test
    void loginConTotpYReutilizarElMismoCodigoFalla() throws Exception {
        String token = iniciarSesion(DatosPrueba.CORREO, DatosPrueba.PASSWORD);
        byte[] secreto = activarTotp(token);

        String desafio = desafio();
        String codigo = codigo(secreto, 1);
        mvc.perform(json(post("/auth/segundo-factor"), new SegundoFactorRequest(desafio, MetodoSegundoFactor.TOTP, codigo)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.tipo").value("SESION_ACTIVA"));

        mvc.perform(json(post("/auth/segundo-factor"), new SegundoFactorRequest(desafio(), MetodoSegundoFactor.TOTP, codigo)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.tipo").value("CODIGO_INVALIDO"));
    }

    @Test
    void codigoDeRecuperacionSirveUnaSolaVez() throws Exception {
        String token = iniciarSesion(DatosPrueba.CORREO, DatosPrueba.PASSWORD);
        List<String> recuperacion = JsonPath.read(activar(token, activarEnrolamiento(token)), "$.datos.codigos");
        mvc.perform(conToken(post("/auth/sesion/cierre"), token)).andExpect(status().isOk());

        String usado = recuperacion.get(0).toLowerCase();
        mvc.perform(json(post("/auth/segundo-factor"), new SegundoFactorRequest(desafio(), MetodoSegundoFactor.RECUPERACION, usado)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.datos.token").isNotEmpty());
        mvc.perform(json(post("/auth/segundo-factor"), new SegundoFactorRequest(desafio(), MetodoSegundoFactor.RECUPERACION, usado)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.tipo").value("CODIGO_INVALIDO"));
    }

    @Test
    void losFallosRepartidosEnVariosDesafiosAgotanElLimiteDelUsuario() throws Exception {
        String token = iniciarSesion(DatosPrueba.CORREO, DatosPrueba.PASSWORD);
        byte[] secreto = activarTotp(token);
        List<String> desafios = List.of(desafio(), desafio(), desafio());
        String incorrecto = codigoIncorrecto(secreto);

        for (String desafio : desafios.subList(0, 2)) {
            for (int intento = 0; intento < 5; intento++) {
                mvc.perform(json(post("/auth/segundo-factor"), new SegundoFactorRequest(desafio, MetodoSegundoFactor.TOTP, incorrecto)))
                        .andExpect(status().is4xxClientError());
            }
        }

        mvc.perform(json(post("/auth/segundo-factor"),
                        new SegundoFactorRequest(desafios.get(2), MetodoSegundoFactor.TOTP, codigo(secreto, 1))))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.tipo").value("DEMASIADOS_INTENTOS"));
    }

    @Test
    void desactivarConCodigosIncorrectosSeBloqueaAunqueDespuesLlegueElCorrecto() throws Exception {
        String token = iniciarSesion(DatosPrueba.CORREO, DatosPrueba.PASSWORD);
        byte[] secreto = activarTotp(token);
        String incorrecto = codigoIncorrecto(secreto);

        for (int intento = 0; intento < 3; intento++) {
            mvc.perform(json(conToken(post("/auth/totp/desactivacion"), token), new CodigoTotpRequest(incorrecto)))
                    .andExpect(status().isUnprocessableEntity())
                    .andExpect(jsonPath("$.tipo").value("CODIGO_INCORRECTO"));
        }

        mvc.perform(json(conToken(post("/auth/totp/desactivacion"), token), new CodigoTotpRequest(codigo(secreto, 1))))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.tipo").value("DEMASIADOS_INTENTOS"));
        mvc.perform(json(conToken(post("/auth/recuperacion/regeneracion"), token), new CodigoTotpRequest(codigo(secreto, 1))))
                .andExpect(status().isTooManyRequests());
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM segundo_factor_totp WHERE usuario_id = ?",
                Integer.class, usuarioIdDe(DatosPrueba.CORREO))).isEqualTo(1);
    }

    @Test
    void elSecretoNoSeGuardaEnClaroYEnrolarDosVecesConTotpActivoFalla() throws Exception {
        String token = iniciarSesion(DatosPrueba.CORREO, DatosPrueba.PASSWORD);
        byte[] secreto = activarTotp(token);

        String guardado = jdbcTemplate.queryForObject("SELECT secreto_cifrado FROM segundo_factor_totp WHERE usuario_id = ?",
                String.class, usuarioIdDe(DatosPrueba.CORREO));
        assertThat(guardado).doesNotContain(new Base32().encodeAsString(secreto));
        mvc.perform(conToken(post("/auth/totp/enrolamiento"), token))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.tipo").value("TOTP_YA_ACTIVO"));
    }

    @Test
    void clienteNoPuedeReiniciarElSegundoFactor() throws Exception {
        String token = iniciarSesion(DatosPrueba.CORREO, DatosPrueba.PASSWORD);

        mvc.perform(conToken(cuerpo(post("/usuarios/segundo-factor/reinicio"), "{\"clienteId\":" + clienteId + "}"), token))
                .andExpect(status().isForbidden());
    }

    @Test
    void ejecutivoReiniciaElSegundoFactorYCierraLaSesionDelCliente() throws Exception {
        String tokenCliente = iniciarSesion(DatosPrueba.CORREO, DatosPrueba.PASSWORD);
        activarTotp(tokenCliente);
        String tokenEjecutivo = iniciarSesionEjecutivo();

        mvc.perform(conToken(cuerpo(post("/usuarios/segundo-factor/reinicio"), "{\"clienteId\":" + clienteId + "}"), tokenEjecutivo))
                .andExpect(status().isOk());

        mvc.perform(conToken(cuerpo(post("/clientes/consulta"), "{}"), tokenCliente))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.tipo").value("SESION_CERRADA"));
        mvc.perform(json(post("/auth/login"), new LoginRequest(DatosPrueba.CORREO, DatosPrueba.PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.datos.metodos.length()").value(1))
                .andExpect(jsonPath("$.datos.metodos[0]").value("CORREO"));
    }

    @Test
    void reinicioDeUnClienteInexistenteResponde404() throws Exception {
        String tokenEjecutivo = iniciarSesionEjecutivo();

        mvc.perform(conToken(cuerpo(post("/usuarios/segundo-factor/reinicio"), "{\"clienteId\":999999}"), tokenEjecutivo))
                .andExpect(status().isNotFound());
    }

    /** Enrola y activa TOTP; comprueba que el login ofrezca los tres métodos. Devuelve el secreto. */
    private byte[] activarTotp(String token) throws Exception {
        byte[] secreto = activarEnrolamiento(token);
        activar(token, secreto);
        mvc.perform(json(post("/auth/login"), new LoginRequest(DatosPrueba.CORREO, DatosPrueba.PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.datos.metodos[0]").value("CORREO"))
                .andExpect(jsonPath("$.datos.metodos[1]").value("TOTP"))
                .andExpect(jsonPath("$.datos.metodos[2]").value("RECUPERACION"));
        return secreto;
    }

    private byte[] activarEnrolamiento(String token) throws Exception {
        String respuesta = mvc.perform(conToken(post("/auth/totp/enrolamiento"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.datos.uriOtpauth").value(org.hamcrest.Matchers.startsWith("otpauth://totp/")))
                .andReturn().getResponse().getContentAsString();
        String secreto = JsonPath.read(respuesta, "$.datos.secreto");
        return new Base32().decode(secreto.replace(" ", ""));
    }

    private String activar(String token, byte[] secreto) throws Exception {
        String respuesta = mvc.perform(json(conToken(post("/auth/totp/activacion"), token),
                        new CodigoTotpRequest(codigo(secreto, 0))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.datos.codigos.length()").value(10))
                .andReturn().getResponse().getContentAsString();
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM notificaciones_correo "
                + "WHERE tipo = 'AVISO_SEGURIDAD' AND detalle = 'TOTP_ACTIVADO'", Integer.class)).isEqualTo(1);
        return respuesta;
    }

    private String desafio() throws Exception {
        return JsonPath.read(mvc.perform(json(post("/auth/login"), new LoginRequest(DatosPrueba.CORREO, DatosPrueba.PASSWORD)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(), "$.datos.desafio");
    }

    private static String codigo(byte[] secreto, int desplazamiento) {
        return String.format("%06d", Totp.codigo(secreto, Totp.paso(Instant.now()) + desplazamiento));
    }

    /** Un código que no coincide con ningún paso de la ventana aceptada (anterior, actual y dos siguientes). */
    private static String codigoIncorrecto(byte[] secreto) {
        List<String> validos = List.of(codigo(secreto, -1), codigo(secreto, 0), codigo(secreto, 1), codigo(secreto, 2));
        for (int candidato = 0; ; candidato++) {
            String codigo = String.format("%06d", candidato);
            if (!validos.contains(codigo)) {
                return codigo;
            }
        }
    }
}
