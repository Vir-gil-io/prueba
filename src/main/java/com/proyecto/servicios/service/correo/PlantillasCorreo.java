package com.proyecto.servicios.service.correo;

import com.proyecto.servicios.config.CorreoProperties;
import com.proyecto.servicios.config.OnboardingProperties;
import com.proyecto.servicios.entity.seguridad.Sesion;
import com.proyecto.servicios.enums.EventoSeguridad;
import com.proyecto.servicios.enums.MetodoSegundoFactor;
import com.proyecto.servicios.enums.Plataforma;
import freemarker.template.Configuration;
import freemarker.template.Template;
import freemarker.template.TemplateException;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.StringWriter;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Locale;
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

    private static final DateTimeFormatter FECHA_HORA =
            DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy 'a las' HH:mm", Locale.forLanguageTag("es-MX"));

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

    /**
     * Aviso de un inicio de sesión: cuándo (en la zona horaria de la operación), desde dónde y con qué
     * segundo factor; si cerró otra sesión, también lo dice. Nunca lleva códigos ni el {@code sid}.
     */
    public MensajeCorreo avisoAcceso(String destinatario, Sesion sesion, MetodoSegundoFactor metodo) {
        Map<String, Object> datos = datosBase(destinatario);
        datos.put("fecha", fechaHora(sesion.getFechaInicio()));
        datos.put("plataforma", nombre(sesion.getPlataforma()));
        datos.put("dispositivo", sesion.getDescripcionDispositivo() == null ? "" : sesion.getDescripcionDispositivo());
        datos.put("metodo", nombre(metodo));
        Sesion anterior = sesion.getSesionReemplazada();
        datos.put("plataformaAnterior", anterior == null ? "" : nombre(anterior.getPlataforma()));
        return armar(destinatario, "Nuevo inicio de sesión en " + propiedades.nombreRemitente(), "aviso-acceso", datos);
    }

    /** Aviso de un cambio en la seguridad de la cuenta, con la hora en que ocurrió. */
    public MensajeCorreo avisoSeguridad(String destinatario, EventoSeguridad evento, OffsetDateTime fecha) {
        Map<String, Object> datos = datosBase(destinatario);
        datos.put("fecha", fechaHora(fecha));
        datos.put("descripcion", descripcion(evento));
        return armar(destinatario, "Aviso de seguridad: " + resumen(evento), "aviso-seguridad", datos);
    }

    private String fechaHora(OffsetDateTime fecha) {
        return FECHA_HORA.format(fecha.atZoneSameInstant(zona));
    }

    private static String nombre(Plataforma plataforma) {
        return switch (plataforma) {
            case WEB -> "la web";
            case MOVIL -> "la app móvil";
        };
    }

    private static String nombre(MetodoSegundoFactor metodo) {
        return switch (metodo) {
            case CORREO -> "código por correo";
            case TOTP -> "app autenticadora";
            case RECUPERACION -> "código de recuperación";
        };
    }

    private static String resumen(EventoSeguridad evento) {
        return switch (evento) {
            case CONTRASENA_CAMBIADA -> "se cambió tu contraseña";
            case TOTP_ACTIVADO -> "se activó la app autenticadora";
            case TOTP_DESACTIVADO -> "se desactivó la app autenticadora";
            case CODIGOS_REGENERADOS -> "se generaron códigos de recuperación nuevos";
            case CODIGO_RECUPERACION_USADO -> "se usó un código de recuperación";
            case SEGUNDO_FACTOR_REINICIADO -> "se reinició tu segundo factor";
        };
    }

    private static String descripcion(EventoSeguridad evento) {
        return switch (evento) {
            case CONTRASENA_CAMBIADA -> "Se cambió la contraseña de tu cuenta.";
            case TOTP_ACTIVADO -> "Se activó la app autenticadora como segundo factor de tu cuenta.";
            case TOTP_DESACTIVADO -> "Se desactivó la app autenticadora y se borraron tus códigos de recuperación. "
                    + "Desde ahora entrarás con el código que te enviamos por correo.";
            case CODIGOS_REGENERADOS -> "Se generaron códigos de recuperación nuevos. Los anteriores ya no sirven.";
            case CODIGO_RECUPERACION_USADO -> "Se usó uno de tus códigos de recuperación para entrar a tu cuenta. "
                    + "Ese código ya no vuelve a servir.";
            case SEGUNDO_FACTOR_REINICIADO -> "Tu ejecutivo reinició tu segundo factor: se quitó la app autenticadora, "
                    + "se borraron tus códigos de recuperación y se cerró tu sesión. Entrarás con el código "
                    + "que te enviamos por correo.";
        };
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
