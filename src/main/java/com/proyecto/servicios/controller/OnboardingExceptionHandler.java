package com.proyecto.servicios.controller;

import com.fasterxml.jackson.databind.exc.InvalidFormatException;
import com.fasterxml.jackson.databind.exc.MismatchedInputException;
import com.proyecto.servicios.model.ErrorResponse;
import com.proyecto.servicios.model.ErrorResponse.ErrorCampo;
import com.proyecto.servicios.service.exception.ConflictoException;
import com.proyecto.servicios.service.exception.ContrasenaInvalidaException;
import com.proyecto.servicios.service.exception.CredencialesInvalidasException;
import com.proyecto.servicios.service.exception.DemasiadosIntentosException;
import com.proyecto.servicios.service.exception.OnboardingException;
import com.proyecto.servicios.service.exception.RecursoNoEncontradoException;
import com.proyecto.servicios.service.exception.ReglaNegocioException;
import com.proyecto.servicios.service.exception.UsuarioInactivoException;
import com.proyecto.servicios.service.exception.ValidacionException;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.validation.FieldError;
import org.springframework.validation.method.ParameterErrors;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Traduce excepciones a respuestas HTTP con el formato {@link ErrorResponse}. Nunca devuelve
 * detalles internos (SQL, clases, trazas): esos se registran en el log.
 *
 * <p>Tiene la menor precedencia porque incluye el manejador genérico de {@link Exception}; el
 * manejador de GestoPago se evalúa antes y conserva sus propias respuestas.</p>
 */
@Slf4j
@RestControllerAdvice
@Order(Ordered.LOWEST_PRECEDENCE)
public class OnboardingExceptionHandler {

    private static final String ERROR_VALIDACION = "ERROR_VALIDACION";

    /** Restricción de la base → tipo de error, para altas concurrentes que superan las validaciones previas. */
    private static final List<String[]> RESTRICCIONES = List.of(
            new String[]{"uq_clientes_curp", "CURP_DUPLICADA", "Ya existe un cliente registrado con la CURP indicada"},
            new String[]{"uq_clientes_rfc", "RFC_DUPLICADO", "Ya existe un cliente registrado con el RFC indicado"},
            new String[]{"uq_clientes_correo", "CORREO_DUPLICADO", "El correo electrónico ya está registrado"},
            new String[]{"uq_usuarios_correo", "CORREO_DUPLICADO", "El correo electrónico ya está registrado"},
            new String[]{"uq_usuarios_cliente", "USUARIO_YA_REGISTRADO", "El cliente ya tiene un usuario de acceso"},
            new String[]{"uq_cuentas_numero_cuenta", "NUMERO_CUENTA_DUPLICADO", "No fue posible asignar un número de cuenta; intente de nuevo"});

    private static final Comparator<ErrorCampo> ORDEN_ERRORES = Comparator
            .comparing(ErrorCampo::campo, Comparator.nullsFirst(Comparator.<String>naturalOrder()))
            .thenComparing(ErrorCampo::mensaje, Comparator.nullsFirst(Comparator.<String>naturalOrder()));

    private final Clock clock;

    public OnboardingExceptionHandler(Clock clock) {
        this.clock = clock;
    }

    @ExceptionHandler(RecursoNoEncontradoException.class)
    public ResponseEntity<ErrorResponse> noEncontrado(RecursoNoEncontradoException e, HttpServletRequest request) {
        return negocio(HttpStatus.NOT_FOUND, e, request);
    }

    @ExceptionHandler(ConflictoException.class)
    public ResponseEntity<ErrorResponse> conflicto(ConflictoException e, HttpServletRequest request) {
        return negocio(HttpStatus.CONFLICT, e, request);
    }

    @ExceptionHandler(ReglaNegocioException.class)
    public ResponseEntity<ErrorResponse> reglaNegocio(ReglaNegocioException e, HttpServletRequest request) {
        return negocio(HttpStatus.UNPROCESSABLE_ENTITY, e, request);
    }

    @ExceptionHandler(CredencialesInvalidasException.class)
    public ResponseEntity<ErrorResponse> credencialesInvalidas(CredencialesInvalidasException e, HttpServletRequest request) {
        return negocio(HttpStatus.UNAUTHORIZED, e, request);
    }

    @ExceptionHandler(UsuarioInactivoException.class)
    public ResponseEntity<ErrorResponse> usuarioInactivo(UsuarioInactivoException e, HttpServletRequest request) {
        return negocio(HttpStatus.FORBIDDEN, e, request);
    }

    @ExceptionHandler(DemasiadosIntentosException.class)
    public ResponseEntity<ErrorResponse> demasiadosIntentos(DemasiadosIntentosException e, HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header(HttpHeaders.RETRY_AFTER, String.valueOf(e.getSegundosEspera()))
                .body(cuerpo(e.getTipo(), e.getMessage(), List.of(), request));
    }

    @ExceptionHandler(ValidacionException.class)
    public ResponseEntity<ErrorResponse> validacionNegocio(ValidacionException e, HttpServletRequest request) {
        String campo = e instanceof ContrasenaInvalidaException ? "password" : null;
        List<ErrorCampo> errores = e.getDetalles().stream().map(detalle -> new ErrorCampo(campo, detalle)).toList();
        return ResponseEntity.badRequest().body(cuerpo(e.getTipo(), e.getMessage(), errores, request));
    }

    /** Errores de Bean Validation en el cuerpo de la petición. */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> cuerpoInvalido(MethodArgumentNotValidException e, HttpServletRequest request) {
        List<ErrorCampo> errores = e.getBindingResult().getAllErrors().stream()
                .map(error -> new ErrorCampo(
                        error instanceof FieldError campo ? campo.getField() : error.getObjectName(),
                        error.getDefaultMessage()))
                .sorted(ORDEN_ERRORES)
                .toList();
        return ResponseEntity.badRequest().body(cuerpo(ERROR_VALIDACION, "La petición contiene datos inválidos", errores, request));
    }

    /**
     * Errores de validación en parámetros de ruta o de consulta. Cuando el método también valida su
     * {@code @RequestBody}, Spring los agrupa aquí: los del cuerpo llegan como {@link ParameterErrors}
     * y se reportan con la ruta del campo (p. ej. {@code datosPersonales.curp}).
     */
    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<ErrorResponse> parametrosInvalidos(HandlerMethodValidationException e, HttpServletRequest request) {
        List<ErrorCampo> errores = e.getAllValidationResults().stream()
                .flatMap(resultado -> resultado instanceof ParameterErrors erroresCuerpo
                        ? erroresCuerpo.getFieldErrors().stream().map(error -> new ErrorCampo(error.getField(), mensaje(error)))
                        : resultado.getResolvableErrors().stream()
                        .map(error -> new ErrorCampo(resultado.getMethodParameter().getParameterName(), mensaje(error))))
                .sorted(ORDEN_ERRORES)
                .toList();
        return ResponseEntity.badRequest().body(cuerpo(ERROR_VALIDACION, "La petición contiene datos inválidos", errores, request));
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorResponse> tipoParametroInvalido(MethodArgumentTypeMismatchException e, HttpServletRequest request) {
        String detalle = e.getRequiredType() != null && e.getRequiredType().isEnum()
                ? "valor no válido; valores permitidos: " + Arrays.toString(e.getRequiredType().getEnumConstants())
                : "valor no válido";
        return ResponseEntity.badRequest().body(cuerpo(ERROR_VALIDACION, "La petición contiene parámetros inválidos",
                List.of(new ErrorCampo(e.getName(), detalle)), request));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> jsonInvalido(HttpMessageNotReadableException e, HttpServletRequest request) {
        List<ErrorCampo> errores = List.of();
        if (e.getCause() instanceof MismatchedInputException formato && !formato.getPath().isEmpty()) {
            String campo = formato.getPath().stream()
                    .map(referencia -> referencia.getFieldName() != null ? referencia.getFieldName() : "[" + referencia.getIndex() + "]")
                    .reduce((a, b) -> b.startsWith("[") ? a + b : a + "." + b)
                    .orElse(null);
            String detalle = "tiene un formato no válido";
            if (formato instanceof InvalidFormatException invalido && invalido.getTargetType() != null
                    && invalido.getTargetType().isEnum()) {
                detalle = "valor no válido; valores permitidos: " + Arrays.toString(invalido.getTargetType().getEnumConstants());
            }
            errores = List.of(new ErrorCampo(campo, detalle));
        }
        return ResponseEntity.badRequest().body(cuerpo("CUERPO_INVALIDO",
                "El cuerpo de la petición no es un JSON válido o tiene tipos incorrectos", errores, request));
    }

    /** Respaldo de las validaciones previas cuando dos peticiones simultáneas chocan en la base. */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorResponse> integridad(DataIntegrityViolationException e, HttpServletRequest request) {
        String causa = String.valueOf(e.getMostSpecificCause().getMessage()).toLowerCase(Locale.ROOT);
        log.warn("Violación de integridad en {}: {}", request.getRequestURI(), e.getMostSpecificCause().getClass().getSimpleName());
        for (String[] restriccion : RESTRICCIONES) {
            if (causa.contains(restriccion[0])) {
                return ResponseEntity.status(HttpStatus.CONFLICT).body(cuerpo(restriccion[1], restriccion[2], List.of(), request));
            }
        }
        if (causa.contains("ck_")) {
            return ResponseEntity.badRequest().body(cuerpo(ERROR_VALIDACION,
                    "Los datos no cumplen las reglas de la base de datos", List.of(), request));
        }
        return ResponseEntity.status(HttpStatus.CONFLICT).body(cuerpo("CONFLICTO_DATOS",
                "La operación entra en conflicto con datos existentes", List.of(), request));
    }

    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    public ResponseEntity<ErrorResponse> concurrencia(ObjectOptimisticLockingFailureException e, HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(cuerpo("CONFLICTO_CONCURRENCIA",
                "El registro fue modificado por otra operación; consúltelo de nuevo e intente otra vez", List.of(), request));
    }

    /**
     * Excepciones de Spring MVC (ruta inexistente, método no permitido, parámetro faltante...) con su
     * propio código HTTP; cualquier otra es un error interno y se registra con su traza.
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> general(Exception e, HttpServletRequest request) {
        if (e instanceof org.springframework.web.ErrorResponse errorSpring) {
            HttpStatusCode status = errorSpring.getStatusCode();
            String mensaje = errorSpring.getBody().getDetail() != null ? errorSpring.getBody().getDetail() : "Petición no válida";
            return ResponseEntity.status(status).body(cuerpo("ERROR_PETICION", mensaje, List.of(), request));
        }
        log.error("Error no controlado en {} {}", request.getMethod(), request.getRequestURI(), e);
        return ResponseEntity.internalServerError().body(cuerpo("ERROR_INTERNO",
                "Ocurrió un error inesperado; intente más tarde", List.of(), request));
    }

    private ResponseEntity<ErrorResponse> negocio(HttpStatus status, OnboardingException e, HttpServletRequest request) {
        log.info("{} {} -> {} {}", request.getMethod(), request.getRequestURI(), status.value(), e.getTipo());
        return ResponseEntity.status(status).body(cuerpo(e.getTipo(), e.getMessage(), List.of(), request));
    }

    private ErrorResponse cuerpo(String tipo, String mensaje, List<ErrorCampo> errores, HttpServletRequest request) {
        ErrorResponse respuesta = new ErrorResponse();
        respuesta.setCodigo(1);
        respuesta.setMensaje(mensaje);
        respuesta.setTipo(tipo);
        respuesta.setErrores(errores);
        respuesta.setRuta(request.getRequestURI());
        respuesta.setFecha(OffsetDateTime.now(clock));
        return respuesta;
    }

    private static String mensaje(MessageSourceResolvable error) {
        return error.getDefaultMessage() != null ? error.getDefaultMessage() : "valor no válido";
    }
}
