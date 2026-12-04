package com.proyecto.servicios.soporte;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayway.jsonpath.JsonPath;
import com.proyecto.servicios.enums.MetodoSegundoFactor;
import com.proyecto.servicios.model.onboarding.LoginRequest;
import com.proyecto.servicios.model.seguridad.DesafioRequest;
import com.proyecto.servicios.model.seguridad.SegundoFactorRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Inicio de sesión completo para las pruebas: contraseña, código por correo y, si el usuario ya tenía
 * una sesión activa, confirmación del reemplazo.
 */
public final class AutenticacionPrueba {

    private AutenticacionPrueba() {
    }

    /** Devuelve el JWT de la nueva sesión. */
    public static String iniciarSesion(MockMvc mvc, ObjectMapper json, BuzonCorreoPrueba buzon,
                                       String correo, String password) throws Exception {
        return iniciarSesion(mvc, json, buzon, new LoginRequest(correo, password));
    }

    public static String iniciarSesion(MockMvc mvc, ObjectMapper json, BuzonCorreoPrueba buzon,
                                       LoginRequest login) throws Exception {
        return JsonPath.read(respuestaInicioSesion(mvc, json, buzon, login), "$.datos.token");
    }

    /** Cuerpo completo de la respuesta que entrega el token ({@code LoginResponse}). */
    public static String respuestaInicioSesion(MockMvc mvc, ObjectMapper json, BuzonCorreoPrueba buzon,
                                               LoginRequest login) throws Exception {
        String desafio = JsonPath.read(exitoso(mvc, json, "/auth/login", login), "$.datos.desafio");
        exitoso(mvc, json, "/auth/segundo-factor/codigo-correo", new DesafioRequest(desafio));
        String codigo = buzon.ultimoCodigoPara(login.correo().trim().toLowerCase());

        MockHttpServletResponse verificacion = enviar(mvc, json, "/auth/segundo-factor",
                new SegundoFactorRequest(desafio, MetodoSegundoFactor.CORREO, codigo));
        if (verificacion.getStatus() == HttpStatus.CONFLICT.value()) {
            return exitoso(mvc, json, "/auth/sesion/reemplazo", new DesafioRequest(desafio));
        }
        return comprobar(verificacion, "/auth/segundo-factor");
    }

    private static String exitoso(MockMvc mvc, ObjectMapper json, String ruta, Object cuerpo) throws Exception {
        return comprobar(enviar(mvc, json, ruta, cuerpo), ruta);
    }

    private static MockHttpServletResponse enviar(MockMvc mvc, ObjectMapper json, String ruta, Object cuerpo)
            throws Exception {
        return mvc.perform(post(ruta).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(cuerpo)))
                .andReturn().getResponse();
    }

    private static String comprobar(MockHttpServletResponse respuesta, String ruta) throws Exception {
        String cuerpo = respuesta.getContentAsString();
        if (respuesta.getStatus() != HttpStatus.OK.value()) {
            throw new AssertionError(ruta + " respondió " + respuesta.getStatus() + ": " + cuerpo);
        }
        return cuerpo;
    }
}
