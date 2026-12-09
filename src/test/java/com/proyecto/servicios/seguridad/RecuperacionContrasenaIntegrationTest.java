package com.proyecto.servicios.seguridad;

import com.proyecto.servicios.model.onboarding.LoginRequest;
import com.proyecto.servicios.model.seguridad.RestablecimientoContrasenaRequest;
import com.proyecto.servicios.model.seguridad.SolicitudRecuperacionRequest;
import com.proyecto.servicios.entity.onboarding.Usuario;
import com.proyecto.servicios.enums.Plataforma;
import com.proyecto.servicios.onboarding.DatosPrueba;
import com.proyecto.servicios.repositorys.onboarding.UsuarioRepository;
import com.proyecto.servicios.repositorys.seguridad.DispositivoRecordadoRepository;
import com.proyecto.servicios.service.seguridad.DispositivoRecordadoService;
import com.proyecto.servicios.soporte.PruebaIntegracion;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;

import java.time.OffsetDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class RecuperacionContrasenaIntegrationTest extends PruebaIntegracion {

    private static final String NUEVA = "Nueva#Clave2026";
    private static final String MENSAJE_SOLICITUD =
            "Si el correo está registrado, te enviamos un código para restablecer tu contraseña";

    @Autowired
    private DispositivoRecordadoService dispositivos;
    @Autowired
    private DispositivoRecordadoRepository dispositivosRecordados;
    @Autowired
    private UsuarioRepository usuarios;

    @BeforeEach
    void registrar() throws Exception {
        registrarCliente(DatosPrueba.registro());
        buzon.limpiar();
    }

    @Test
    void conElCodigoDelCorreoRestableceLaContrasenaYCierraLasSesiones() throws Exception {
        String token = iniciarSesion(DatosPrueba.CORREO, DatosPrueba.PASSWORD);

        String respuesta = solicitar("Juan.Perez@Correo.com")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.codigo").value(0))
                .andExpect(jsonPath("$.mensaje").value(MENSAJE_SOLICITUD))
                .andExpect(jsonPath("$.datos.expiraEn").value(600))
                .andReturn().getResponse().getContentAsString();
        String codigo = buzon.ultimoCodigoPara(DatosPrueba.CORREO);
        assertThat(respuesta).doesNotContain(codigo);
        assertThat(jdbcTemplate.queryForObject("SELECT codigo_hmac FROM recuperaciones_contrasena", String.class))
                .hasSize(44).doesNotContain(codigo);

        restablecer(codigo, NUEVA).andExpect(status().isOk())
                .andExpect(jsonPath("$.mensaje").value("Listo, ya puedes entrar con tu nueva contraseña"));

        mvc.perform(conToken(cuerpo(post("/clientes/consulta"), "{}"), token)).andExpect(status().isUnauthorized());
        mvc.perform(json(post("/auth/login"), new LoginRequest(DatosPrueba.CORREO, DatosPrueba.PASSWORD)))
                .andExpect(status().isUnauthorized());
        mvc.perform(json(post("/auth/login"), new LoginRequest(DatosPrueba.CORREO, NUEVA)))
                .andExpect(status().isOk());
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM notificaciones_correo "
                + "WHERE tipo = 'AVISO_SEGURIDAD' AND detalle = 'CONTRASENA_RESTABLECIDA'", Integer.class)).isEqualTo(1);
        assertThat(buzon.huboEnvioDentroDeTransaccion()).isFalse();
    }

    @Test
    void unCorreoNoRegistradoRecibeLaMismaRespuestaYNoSeLeEnviaNada() throws Exception {
        String registrado = solicitar(DatosPrueba.CORREO).andReturn().getResponse().getContentAsString();
        String desconocido = solicitar("nadie@correo.com").andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(desconocido).isEqualTo(registrado);
        assertThat(buzon.mensajesPara("nadie@correo.com")).isEmpty();
        assertThat(buzon.mensajesPara(DatosPrueba.CORREO)).hasSize(1);
    }

    @Test
    void unUsuarioInactivoNoRecibeCodigo() throws Exception {
        jdbcTemplate.update("UPDATE usuarios SET activo = FALSE WHERE correo = ?", DatosPrueba.CORREO);

        solicitar(DatosPrueba.CORREO).andExpect(status().isOk());

        assertThat(buzon.mensajesPara(DatosPrueba.CORREO)).isEmpty();
        restablecer("123456", NUEVA).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.tipo").value("CODIGO_NO_VIGENTE"));
    }

    @Test
    void cadaCodigoIncorrectoDescuentaUnIntentoYAlAgotarlosHayQuePedirOtro() throws Exception {
        solicitar(DatosPrueba.CORREO);
        String codigo = buzon.ultimoCodigoPara(DatosPrueba.CORREO);
        String incorrecto = codigo.equals("000000") ? "111111" : "000000";

        restablecer(incorrecto, NUEVA).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.codigo").value(1))
                .andExpect(jsonPath("$.tipo").value("CODIGO_INCORRECTO"))
                .andExpect(jsonPath("$.mensaje").value(containsString("Te quedan 4 intentos")));
        for (int i = 0; i < 3; i++) {
            restablecer(incorrecto, NUEVA).andExpect(jsonPath("$.tipo").value("CODIGO_INCORRECTO"));
        }
        restablecer(incorrecto, NUEVA).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.tipo").value("CODIGO_NO_VIGENTE"));
        restablecer(codigo, NUEVA).andExpect(jsonPath("$.tipo").value("CODIGO_NO_VIGENTE"));

        mvc.perform(json(post("/auth/login"), new LoginRequest(DatosPrueba.CORREO, DatosPrueba.PASSWORD)))
                .andExpect(status().isOk());
    }

    @Test
    void soloSirveElUltimoCodigoYUnaSolaVez() throws Exception {
        solicitar(DatosPrueba.CORREO);
        String primero = buzon.ultimoCodigoPara(DatosPrueba.CORREO);
        solicitar(DatosPrueba.CORREO);
        String segundo = buzon.ultimoCodigoPara(DatosPrueba.CORREO);

        if (!primero.equals(segundo)) {
            restablecer(primero, NUEVA).andExpect(jsonPath("$.tipo").value("CODIGO_INCORRECTO"));
        }
        restablecer(segundo, NUEVA).andExpect(status().isOk());
        restablecer(segundo, "Otra#Clave2027").andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.tipo").value("CODIGO_NO_VIGENTE"));
    }

    @Test
    void elCodigoVencidoNoSirve() throws Exception {
        solicitar(DatosPrueba.CORREO);
        String codigo = buzon.ultimoCodigoPara(DatosPrueba.CORREO);
        jdbcTemplate.update("UPDATE recuperaciones_contrasena SET expira = ?", OffsetDateTime.now().minusSeconds(1));

        restablecer(codigo, NUEVA).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.tipo").value("CODIGO_NO_VIGENTE"));
    }

    @Test
    void unaContrasenaDebilSeRechazaSinGastarElCodigo() throws Exception {
        solicitar(DatosPrueba.CORREO);
        String codigo = buzon.ultimoCodigoPara(DatosPrueba.CORREO);

        restablecer(codigo, "corta").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores[0].campo").value("nueva"));
        restablecer("12ab", NUEVA).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores[0].campo").value("codigo"));

        restablecer(codigo, NUEVA).andExpect(status().isOk());
    }

    @Test
    void siElProveedorDeCorreoFallaResponde503YElCodigoNoQuedaGuardado() throws Exception {
        buzon.fallarSiguienteEnvio();

        solicitar(DatosPrueba.CORREO).andExpect(status().isServiceUnavailable());

        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM recuperaciones_contrasena", Integer.class)).isZero();
        assertThat(buzon.huboEnvioDentroDeTransaccion()).isFalse();
    }

    @Test
    void restablecerBorraLasLlavesDelUsuario() throws Exception {
        Usuario usuario = usuarios.findByCorreo(DatosPrueba.CORREO).orElseThrow();
        dispositivos.emitir(usuario, Plataforma.WEB, "Chrome en Windows");
        dispositivos.emitir(usuario, Plataforma.MOVIL, "Pixel 8");
        assertThat(dispositivosRecordados.countByUsuario_Id(usuario.getId())).isEqualTo(2);

        solicitar(DatosPrueba.CORREO).andExpect(status().isOk());
        restablecer(buzon.ultimoCodigoPara(DatosPrueba.CORREO), NUEVA).andExpect(status().isOk());

        assertThat(dispositivosRecordados.countByUsuario_Id(usuario.getId())).isZero();
    }

    private ResultActions solicitar(String correo) throws Exception {
        return mvc.perform(json(post("/auth/contrasena/recuperacion"), new SolicitudRecuperacionRequest(correo)));
    }

    private ResultActions restablecer(String codigo, String nueva) throws Exception {
        return mvc.perform(json(post("/auth/contrasena/restablecimiento"),
                new RestablecimientoContrasenaRequest(DatosPrueba.CORREO, codigo, nueva)));
    }
}
