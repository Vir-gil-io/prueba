package com.proyecto.servicios.seguridad;

import com.jayway.jsonpath.JsonPath;
import com.proyecto.servicios.enums.MetodoSegundoFactor;
import com.proyecto.servicios.enums.Plataforma;
import com.proyecto.servicios.model.onboarding.LoginRequest;
import com.proyecto.servicios.model.seguridad.CambioContrasenaRequest;
import com.proyecto.servicios.model.seguridad.DesafioRequest;
import com.proyecto.servicios.model.seguridad.SegundoFactorRequest;
import com.proyecto.servicios.onboarding.DatosPrueba;
import com.proyecto.servicios.service.AuthService;
import com.proyecto.servicios.service.correo.EnvioBandejaCorreo;
import com.proyecto.servicios.service.correo.MensajeCorreo;
import com.proyecto.servicios.service.exception.SesionActivaException;
import com.proyecto.servicios.soporte.AutenticacionPrueba;
import com.proyecto.servicios.soporte.PruebaIntegracion;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AutenticacionIntegrationTest extends PruebaIntegracion {

    @Autowired
    private AuthService authService;
    @Autowired
    private EnvioBandejaCorreo envioBandejaCorreo;

    @BeforeEach
    void registrar() throws Exception {
        registrarCliente(DatosPrueba.registro());
    }

    @Test
    void flujoCompletoDevuelveTokenUsable() throws Exception {
        mvc.perform(json(post("/auth/login"), new LoginRequest(DatosPrueba.CORREO, DatosPrueba.PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.datos.desafio").isNotEmpty())
                .andExpect(jsonPath("$.datos.metodos[0]").value("CORREO"))
                .andExpect(jsonPath("$.datos.correoEnmascarado").value(containsString("***")))
                .andExpect(jsonPath("$.datos.token").doesNotExist());

        String token = iniciarSesion(DatosPrueba.CORREO, DatosPrueba.PASSWORD);

        mvc.perform(conToken(cuerpo(post("/clientes/consulta"), "{}"), token)).andExpect(status().isOk());
    }

    @Test
    void cadaInicioDeSesionDejaUnAvisoDeAccesoQueLaBandejaEnvia() throws Exception {
        iniciarSesion(DatosPrueba.CORREO, DatosPrueba.PASSWORD);
        Integer usuarioId = usuarioIdDe(DatosPrueba.CORREO);

        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM notificaciones_correo "
                + "WHERE tipo = 'AVISO_ACCESO' AND usuario_id = ?", Integer.class, usuarioId)).isEqualTo(1);

        assertThat(envioBandejaCorreo.procesar()).isEqualTo(1);
        assertThat(buzon.mensajesPara(DatosPrueba.CORREO)).extracting(MensajeCorreo::asunto)
                .contains("Nuevo inicio de sesión en Ventanilla");
        assertThat(jdbcTemplate.queryForObject("SELECT estatus FROM notificaciones_correo WHERE usuario_id = ?",
                String.class, usuarioId)).isEqualTo("ENVIADA");
        assertThat(envioBandejaCorreo.procesar()).isZero();
    }

    @Test
    void trasCambiarLaContrasenaSoloEntraConLaNueva() throws Exception {
        String token = iniciarSesion(DatosPrueba.CORREO, DatosPrueba.PASSWORD);

        mvc.perform(json(conToken(post("/auth/contrasena/cambio"), token),
                        new CambioContrasenaRequest(DatosPrueba.PASSWORD, "Nueva#Clave2026")))
                .andExpect(status().isOk());

        mvc.perform(json(post("/auth/login"), new LoginRequest(DatosPrueba.CORREO, DatosPrueba.PASSWORD)))
                .andExpect(status().isUnauthorized());
        mvc.perform(json(post("/auth/login"), new LoginRequest(DatosPrueba.CORREO, "Nueva#Clave2026")))
                .andExpect(status().isOk());
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM notificaciones_correo "
                + "WHERE tipo = 'AVISO_SEGURIDAD' AND detalle = 'CONTRASENA_CAMBIADA'", Integer.class)).isEqualTo(1);
    }

    @Test
    void cambioDeContrasenaConLaActualIncorrectaResponde422YSinTokenResponde401() throws Exception {
        String token = iniciarSesion(DatosPrueba.CORREO, DatosPrueba.PASSWORD);
        CambioContrasenaRequest incorrecta = new CambioContrasenaRequest("Otra#Clave99", "Nueva#Clave2026");

        mvc.perform(json(conToken(post("/auth/contrasena/cambio"), token), incorrecta))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.tipo").value("CONTRASENA_ACTUAL_INCORRECTA"));
        mvc.perform(json(conToken(post("/auth/contrasena/cambio"), token),
                        new CambioContrasenaRequest(DatosPrueba.PASSWORD, "corta")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores[0].campo").value("nueva"));
        mvc.perform(json(post("/auth/contrasena/cambio"), incorrecta))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void elCodigoLlegaPorCorreoYNuncaEnLaRespuesta() throws Exception {
        String desafio = desafio(new LoginRequest(DatosPrueba.CORREO, DatosPrueba.PASSWORD));

        String respuesta = mvc.perform(json(post("/auth/segundo-factor/codigo-correo"), new DesafioRequest(desafio)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.datos.expiraEn").value(300))
                .andReturn().getResponse().getContentAsString();

        String codigo = buzon.ultimoCodigoPara(DatosPrueba.CORREO);
        assertThat(respuesta).doesNotContain(codigo);
        assertThat(jdbcTemplate.queryForObject("SELECT codigo_correo_hmac FROM desafios_autenticacion WHERE id = ?",
                String.class, desafio)).hasSize(44).doesNotContain(codigo);
    }

    @Test
    void conSesionActivaResponde409YReemplazoInvalidaLaAnterior() throws Exception {
        String anterior = AutenticacionPrueba.iniciarSesion(mvc, objectMapper, buzon,
                new LoginRequest(DatosPrueba.CORREO, DatosPrueba.PASSWORD, Plataforma.MOVIL, "Pixel 8"));
        String desafio = desafioConCodigo(new LoginRequest(DatosPrueba.CORREO, DatosPrueba.PASSWORD));

        mvc.perform(json(post("/auth/segundo-factor"), new SegundoFactorRequest(desafio, MetodoSegundoFactor.CORREO,
                        buzon.ultimoCodigoPara(DatosPrueba.CORREO))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.tipo").value("SESION_ACTIVA"))
                .andExpect(jsonPath("$.sesionActiva.plataforma").value("MOVIL"))
                .andExpect(jsonPath("$.sesionActiva.dispositivo").value("Pixel 8"))
                .andExpect(content().string(not(containsString("sid"))));
        mvc.perform(conToken(cuerpo(post("/clientes/consulta"), "{}"), anterior))
                .andExpect(status().isOk());

        String nuevo = JsonPath.read(mvc.perform(json(post("/auth/sesion/reemplazo"), new DesafioRequest(desafio)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(), "$.datos.token");

        mvc.perform(conToken(cuerpo(post("/clientes/consulta"), "{}"), anterior))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.tipo").value("SESION_REEMPLAZADA"));
        mvc.perform(conToken(cuerpo(post("/clientes/consulta"), "{}"), nuevo)).andExpect(status().isOk());
        mvc.perform(json(post("/auth/sesion/reemplazo"), new DesafioRequest(desafio)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.tipo").value("DESAFIO_INVALIDO"));
    }

    @Test
    void dosReemplazosSimultaneosDejanUnaSolaSesionActiva() throws Exception {
        iniciarSesion(DatosPrueba.CORREO, DatosPrueba.PASSWORD);
        String primero = desafioVerificadoConSesionActiva();
        String segundo = desafioVerificadoConSesionActiva();

        CyclicBarrier salida = new CyclicBarrier(2);
        ExecutorService hilos = Executors.newFixedThreadPool(2);
        List<Future<?>> resultados = new ArrayList<>();
        for (String desafio : List.of(primero, segundo)) {
            resultados.add(hilos.submit(() -> {
                salida.await(5, TimeUnit.SECONDS);
                return authService.reemplazarSesion(new DesafioRequest(desafio));
            }));
        }
        hilos.shutdown();
        assertThat(hilos.awaitTermination(30, TimeUnit.SECONDS)).isTrue();

        for (Future<?> resultado : resultados) {
            try {
                resultado.get();
            } catch (java.util.concurrent.ExecutionException e) {
                assertThat(e.getCause()).isInstanceOf(SesionActivaException.class);
            }
        }
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM sesiones WHERE usuario_id = ? AND estatus = 'ACTIVA'", Integer.class,
                usuarioIdDe(DatosPrueba.CORREO))).isEqualTo(1);
    }

    @Test
    void proveedorDeCorreoCaidoResponde503YPermiteReintentar() throws Exception {
        String desafio = desafio(new LoginRequest(DatosPrueba.CORREO, DatosPrueba.PASSWORD));
        buzon.fallarSiguienteEnvio();

        mvc.perform(json(post("/auth/segundo-factor/codigo-correo"), new DesafioRequest(desafio)))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.tipo").value("CORREO_NO_DISPONIBLE"));
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM envios_codigo_correo WHERE usuario_id = ?",
                Integer.class, usuarioIdDe(DatosPrueba.CORREO))).isZero();

        mvc.perform(json(post("/auth/segundo-factor/codigo-correo"), new DesafioRequest(desafio)))
                .andExpect(status().isOk());
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM envios_codigo_correo WHERE usuario_id = ?",
                Integer.class, usuarioIdDe(DatosPrueba.CORREO))).isEqualTo(1);
    }

    @Test
    void elCodigoSeEnviaFueraDeLaTransaccionYUnEnvioFallidoConservaElCodigoAnterior() throws Exception {
        String desafio = desafio(new LoginRequest(DatosPrueba.CORREO, DatosPrueba.PASSWORD));
        mvc.perform(json(post("/auth/segundo-factor/codigo-correo"), new DesafioRequest(desafio)))
                .andExpect(status().isOk());
        String codigo = buzon.ultimoCodigoPara(DatosPrueba.CORREO);
        assertThat(buzon.huboEnvioDentroDeTransaccion()).isFalse();

        buzon.fallarSiguienteEnvio();
        mvc.perform(json(post("/auth/segundo-factor/codigo-correo"), new DesafioRequest(desafio)))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.tipo").value("CORREO_NO_DISPONIBLE"));

        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM envios_codigo_correo WHERE usuario_id = ?",
                Integer.class, usuarioIdDe(DatosPrueba.CORREO))).isEqualTo(1);
        mvc.perform(json(post("/auth/segundo-factor"), new SegundoFactorRequest(desafio, MetodoSegundoFactor.CORREO, codigo)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.datos.token").isNotEmpty());
    }

    @Test
    void codigoIncorrectoResponde401YCincoFallosBloquean429() throws Exception {
        String desafio = desafioConCodigo(new LoginRequest(DatosPrueba.CORREO, DatosPrueba.PASSWORD));
        String correcto = buzon.ultimoCodigoPara(DatosPrueba.CORREO);
        String incorrecto = correcto.equals("000000") ? "111111" : "000000";
        SegundoFactorRequest fallido = new SegundoFactorRequest(desafio, MetodoSegundoFactor.CORREO, incorrecto);

        mvc.perform(json(post("/auth/segundo-factor"), fallido))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.tipo").value("CODIGO_INVALIDO"))
                .andExpect(jsonPath("$.mensaje").value("El código no es correcto. Te quedan 4 intentos"));
        for (int i = 0; i < 3; i++) {
            mvc.perform(json(post("/auth/segundo-factor"), fallido)).andExpect(status().isUnauthorized());
        }
        mvc.perform(json(post("/auth/segundo-factor"), fallido))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.tipo").value("DESAFIO_BLOQUEADO"));

        mvc.perform(json(post("/auth/segundo-factor"),
                        new SegundoFactorRequest(desafio, MetodoSegundoFactor.CORREO, correcto)))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.tipo").value("DESAFIO_BLOQUEADO"));
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM sesiones WHERE usuario_id = ?", Integer.class,
                usuarioIdDe(DatosPrueba.CORREO))).isZero();
    }

    @Test
    void desafioConFormatoInvalidoResponde400() throws Exception {
        mvc.perform(cuerpo(post("/auth/segundo-factor/codigo-correo"), "{\"desafio\":\"<script>\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(header().doesNotExist("Retry-After"));
    }

    private String desafio(LoginRequest login) throws Exception {
        return JsonPath.read(mvc.perform(json(post("/auth/login"), login))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(), "$.datos.desafio");
    }

    private String desafioConCodigo(LoginRequest login) throws Exception {
        String desafio = desafio(login);
        mvc.perform(json(post("/auth/segundo-factor/codigo-correo"), new DesafioRequest(desafio)))
                .andExpect(status().isOk());
        return desafio;
    }

    private String desafioVerificadoConSesionActiva() throws Exception {
        String desafio = desafioConCodigo(new LoginRequest(DatosPrueba.CORREO, DatosPrueba.PASSWORD));
        mvc.perform(json(post("/auth/segundo-factor"), new SegundoFactorRequest(desafio, MetodoSegundoFactor.CORREO,
                        buzon.ultimoCodigoPara(DatosPrueba.CORREO))))
                .andExpect(status().isConflict());
        return desafio;
    }
}
