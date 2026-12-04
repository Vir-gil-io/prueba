package com.proyecto.servicios.service.correo;

import com.proyecto.servicios.config.CorreoProperties;
import com.proyecto.servicios.config.OnboardingProperties;
import freemarker.template.Configuration;
import freemarker.template.Template;
import freemarker.template.TemplateException;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.StringWriter;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.Map;

/**
 * Arma los correos con plantillas FreeMarker de {@code templates/correo}: una versión HTML
 * ({@code .html.ftlh}, que escapa automáticamente los datos) y otra de texto plano ({@code .txt.ftl}).
 *
 * <p>Usa su propia configuración de FreeMarker y no la de Spring MVC, para no competir con el bean
 * que crea la autoconfiguración de Boot.</p>
 */
@Component
public class PlantillasCorreo {

    private final Configuration plantillas;
    private final CorreoProperties propiedades;
    private final ZoneId zona;

    public PlantillasCorreo(CorreoProperties propiedades, OnboardingProperties onboarding) {
        this.plantillas = crearConfiguracion();
        this.propiedades = propiedades;
        this.zona = onboarding.zona();
    }

    /** Correo con el código de verificación del inicio de sesión. */
    public MensajeCorreo codigoVerificacion(String destinatario, String codigo, Duration vigencia) {
        Map<String, Object> datos = datosBase(destinatario);
        datos.put("codigo", codigo);
        datos.put("vigencia", minutos(vigencia));
        return armar(destinatario, "Tu código de verificación: " + codigo, "codigo-verificacion", datos);
    }

    private Map<String, Object> datosBase(String destinatario) {
        Map<String, Object> datos = new HashMap<>();
        datos.put("destinatario", destinatario);
        datos.put("producto", propiedades.nombreRemitente());
        datos.put("urlWeb", propiedades.urlWeb());
        return datos;
    }

    private MensajeCorreo armar(String destinatario, String asunto, String plantilla, Map<String, Object> datos) {
        return new MensajeCorreo(destinatario, asunto,
                procesar(plantilla + ".html.ftlh", datos), procesar(plantilla + ".txt.ftl", datos));
    }

    static String minutos(Duration duracion) {
        long minutos = Math.max(1, duracion.toMinutes());
        return minutos == 1 ? "1 minuto" : minutos + " minutos";
    }

    private String procesar(String nombre, Map<String, Object> datos) {
        try {
            Template plantilla = plantillas.getTemplate(nombre);
            StringWriter salida = new StringWriter();
            plantilla.process(datos, salida);
            return salida.toString();
        } catch (IOException e) {
            throw new UncheckedIOException("No se encontró la plantilla de correo " + nombre, e);
        } catch (TemplateException e) {
            throw new IllegalStateException("La plantilla de correo " + nombre + " no se pudo procesar", e);
        }
    }

    private static Configuration crearConfiguracion() {
        Configuration configuracion = new Configuration(Configuration.VERSION_2_3_32);
        configuracion.setClassForTemplateLoading(PlantillasCorreo.class, "/templates/correo");
        configuracion.setDefaultEncoding(StandardCharsets.UTF_8.name());
        configuracion.setRecognizeStandardFileExtensions(true);
        configuracion.setLogTemplateExceptions(false);
        configuracion.setWrapUncheckedExceptions(true);
        configuracion.setFallbackOnNullLoopVariable(false);
        return configuracion;
    }
}
