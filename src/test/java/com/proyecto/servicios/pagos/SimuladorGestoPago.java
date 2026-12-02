package com.proyecto.servicios.pagos;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;

/**
 * Servidor HTTP local que imita sendTx.do y confirmTx.do de GestoPago con las respuestas de su
 * documentación. Registra cada petición recibida (headers y formulario) para que la prueba verifique
 * qué salió de la aplicación. Solo usa el JDK: no agrega dependencias.
 */
final class SimuladorGestoPago implements AutoCloseable {

    static final String EXITO_SERVICIO = """
            <?xml version='1.0' encoding='UTF-8'?>
            <RESPONSE><ID_TX>291620941</ID_TX><NUM_AUTORIZACION>%s</NUM_AUTORIZACION><SALDO>154997.91</SALDO>
            <COMISION>6.0</COMISION><FECHA>25/Feb/2022 18:59:34</FECHA><MONTO>937.99</MONTO>
            <MENSAJE><CODIGO>01</CODIGO><TEXTO>Operacion realizada con exito</TEXTO><REFERENCIA>25720381</REFERENCIA>
            </MENSAJE></RESPONSE>""";
    static final String EXITO_CANJEABLE = """
            <RESPONSE><ID_TX>291676393</ID_TX><NUM_AUTORIZACION>65765544</NUM_AUTORIZACION><SALDO>154697.91</SALDO>
            <MENSAJE><CODIGO>01</CODIGO><PIN>40919958</PIN><legend><![CDATA[Visita el sitio e ingresa el codigo]]></legend>
            <TEXTO>Operacion realizada con exito</TEXTO></MENSAJE></RESPONSE>""";
    static final String SALDO_INSUFICIENTE = """
            <RESPONSE><NUM_AUTORIZACION>-1</NUM_AUTORIZACION><MENSAJE><CODIGO>02</CODIGO>
            <TEXTO>Saldo insuficiente</TEXTO></MENSAJE></RESPONSE>""";
    static final String TIEMPO_AGOTADO = """
            <RESPONSE><NUM_AUTORIZACION>-1</NUM_AUTORIZACION><MENSAJE><CODIGO>82</CODIGO>
            <TEXTO>Tiempo de espera alcanzado, la transaccion no ha sido registrada</TEXTO></MENSAJE></RESPONSE>""";
    static final String CONFIRMADA = """
            <RESPONSE><NUM_AUTORIZACION>100024988</NUM_AUTORIZACION><MENSAJE><CODIGO>06</CODIGO>
            <TEXTO>La transaccion fue aplicada exitosamente.</TEXTO><ID_TX>291437188</ID_TX></MENSAJE></RESPONSE>""";
    static final String NO_APLICADA = """
            <RESPONSE><NUM_AUTORIZACION>0</NUM_AUTORIZACION><MENSAJE><CODIGO>70</CODIGO>
            <TEXTO>La transaccion no fue aplicada</TEXTO><ID_TX>-1</ID_TX></MENSAJE></RESPONSE>""";
    static final String TOKEN_EXPIRADO = "{\"success\": false, \"token\": \"EXPIRED\", \"message\": \"Your token is expired\"}";

    private final HttpServer servidor;
    private final Deque<Respuesta> respuestas = new ArrayDeque<>();
    private final List<Peticion> peticiones = new CopyOnWriteArrayList<>();
    private volatile Respuesta porOmision = xml(EXITO_SERVICIO.formatted("100074211"));

    SimuladorGestoPago() throws IOException {
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/sistema/service/", this::atender);
        servidor.setExecutor(Executors.newCachedThreadPool());
        servidor.start();
    }

    String url() {
        return "http://127.0.0.1:" + servidor.getAddress().getPort();
    }

    /** Respuestas en orden para las siguientes peticiones; después se usa la respuesta por omisión. */
    synchronized void responder(Respuesta... siguientes) {
        respuestas.addAll(List.of(siguientes));
    }

    void responderSiempre(Respuesta respuesta) {
        porOmision = respuesta;
    }

    synchronized void reiniciar() {
        respuestas.clear();
        peticiones.clear();
        porOmision = xml(EXITO_SERVICIO.formatted("100074211"));
    }

    List<Peticion> peticiones() {
        return List.copyOf(peticiones);
    }

    static Respuesta xml(String cuerpo) {
        return new Respuesta(200, "text/xml;charset=UTF-8", cuerpo, 0);
    }

    static Respuesta lenta(String cuerpo, long demoraMs) {
        return new Respuesta(200, "text/xml;charset=UTF-8", cuerpo, demoraMs);
    }

    static Respuesta estado(int status, String cuerpo) {
        return new Respuesta(status, "application/json", cuerpo, 0);
    }

    private void atender(HttpExchange intercambio) throws IOException {
        try (intercambio) {
            String cuerpo = new String(intercambio.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            peticiones.add(new Peticion(intercambio.getRequestMethod(), intercambio.getRequestURI().getPath(),
                    intercambio.getRequestURI().getRawQuery(), intercambio.getRequestHeaders().getFirst("Authorization"),
                    intercambio.getRequestHeaders().getFirst("X-API-Key"),
                    intercambio.getRequestHeaders().getFirst("Content-Type"), formulario(cuerpo)));
            Respuesta respuesta = siguiente();
            if (respuesta.demoraMs() > 0) {
                Thread.sleep(respuesta.demoraMs());
            }
            byte[] bytes = respuesta.cuerpo().getBytes(StandardCharsets.UTF_8);
            intercambio.getResponseHeaders().add("Content-Type", respuesta.tipo());
            intercambio.sendResponseHeaders(respuesta.status(), bytes.length);
            try (OutputStream salida = intercambio.getResponseBody()) {
                salida.write(bytes);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (IOException e) {
            // El cliente cerró la conexión por timeout: es justo el escenario que se simula.
        }
    }

    private synchronized Respuesta siguiente() {
        Respuesta respuesta = respuestas.poll();
        return respuesta != null ? respuesta : porOmision;
    }

    private static Map<String, String> formulario(String cuerpo) {
        Map<String, String> campos = new LinkedHashMap<>();
        if (cuerpo.isBlank()) {
            return campos;
        }
        for (String par : cuerpo.split("&")) {
            int igual = par.indexOf('=');
            campos.put(URLDecoder.decode(par.substring(0, igual), StandardCharsets.UTF_8),
                    URLDecoder.decode(par.substring(igual + 1), StandardCharsets.UTF_8));
        }
        return campos;
    }

    @Override
    public void close() {
        servidor.stop(0);
    }

    record Respuesta(int status, String tipo, String cuerpo, long demoraMs) {
    }

    record Peticion(String metodo, String ruta, String query, String authorization, String apiKey,
                    String contentType, Map<String, String> formulario) {
    }
}
