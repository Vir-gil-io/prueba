package com.proyecto.servicios.controller;

import com.fasterxml.jackson.databind.exc.InvalidFormatException;
import com.fasterxml.jackson.databind.exc.MismatchedInputException;
import com.fasterxml.jackson.databind.exc.UnrecognizedPropertyException;
import com.proyecto.servicios.client.exception.GestoPagoAuthenticationException;
import com.proyecto.servicios.client.exception.GestoPagoIntegrationException;
import com.proyecto.servicios.client.exception.GestoPagoResponseException;
import com.proyecto.servicios.client.exception.GestoPagoTimeoutException;
import com.proyecto.servicios.model.ErrorResponse.ErrorCampo;
import com.proyecto.servicios.model.ErrorResponse;
import com.proyecto.servicios.model.ErrorSesionActivaResponse;
import com.proyecto.servicios.model.GestoPagoErrorResponse;
import com.proyecto.servicios.security.SesionInvalidaException;
import com.proyecto.servicios.service.exception.CatalogoCacheException;
import com.proyecto.servicios.service.exception.CodigosPostalesNoDisponiblesException;
import com.proyecto.servicios.service.exception.ConflictoException;
import com.proyecto.servicios.service.exception.ContrasenaInvalidaException;
import com.proyecto.servicios.service.exception.CorreoNoDisponibleException;
import com.proyecto.servicios.service.exception.CredencialesInvalidasException;
import com.proyecto.servicios.service.exception.DemasiadosIntentosException;
import com.proyecto.servicios.service.exception.LimiteSolicitudesException;
import com.proyecto.servicios.service.exception.NoAutenticadoException;
import com.proyecto.servicios.service.exception.OnboardingException;
import com.proyecto.servicios.service.exception.OperacionNoAutorizadaException;
import com.proyecto.servicios.service.exception.PagoNoProcesadoException;
import com.proyecto.servicios.service.exception.PagosNoDisponiblesException;
import com.proyecto.servicios.service.exception.RecursoNoEncontradoException;
import com.proyecto.servicios.service.exception.ReglaNegocioException;
import com.proyecto.servicios.service.exception.SesionActivaException;
import com.proyecto.servicios.service.exception.UsuarioInactivoException;
import com.proyecto.servicios.service.exception.ValidacionException;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Manejador global de excepciones: el único punto donde los errores se convierten en respuestas HTTP.
 * Los controladores no validan ni atrapan excepciones; cada tipo de error tiene aquí su
 * {@code @ExceptionHandler} con el código de estado que le corresponde y un mensaje específico.
 *
 * <p>Todas las respuestas usan {@link ErrorResponse} ({@code codigo} 1, {@code mensaje}, {@code tipo}
 * estable, detalle por campo, ruta y fecha). Nunca se devuelven trazas, SQL ni nombres de clases:
 * esos detalles solo se registran en el log.</p>
 */
@Slf4j
@RestControllerAdvice
public class ManejadorGlobalExcepciones {

    private static final String ERROR_VALIDACION = "ERROR_VALIDACION";
    private static final String MENSAJE_DATOS_INVALIDOS = "La petición contiene datos inválidos";

    /** Restricción de la base → tipo de error, para altas concurrentes que superan las validaciones previas. */
    private static final List<String[]> RESTRICCIONES = List.of(
            new String[]{"uq_clientes_curp", "CURP_DUPLICADA", "Ya existe un cliente registrado con la CURP indicada"},
            new String[]{"uq_clientes_rfc", "RFC_DUPLICADO", "Ya existe un cliente registrado con el RFC indicado"},
            new String[]{"uq_clientes_correo", "CORREO_DUPLICADO", "El correo electrónico ya está registrado"},
            new String[]{"uq_usuarios_correo", "CORREO_DUPLICADO", "El correo electrónico ya está registrado"},
            new String[]{"uq_usuarios_cliente", "USUARIO_YA_REGISTRADO", "El cliente ya tiene un usuario de acceso"},
            new String[]{"uq_cuentas_numero_cuenta", "NUMERO_CUENTA_DUPLICADO",
                    "No fue posible asignar un número de cuenta; intente de nuevo"},
            new String[]{"uq_pagos_servicio_idempotencia", "CLAVE_IDEMPOTENCIA_REUTILIZADA",
                    "La clave de idempotencia ya se usó para otro pago"},
            new String[]{"uq_movimientos_cuenta_idempotencia", "CLAVE_IDEMPOTENCIA_REUTILIZADA",
                    "La clave de idempotencia ya se usó para otro abono de esta cuenta"},
            new String[]{"uq_pagos_servicio_upc", "CONFLICTO_DATOS",
                    "No fue posible registrar el pago; intente de nuevo con una clave de idempotencia nueva"});

    private static final Comparator<ErrorCampo> ORDEN_ERRORES = Comparator
            .comparing(ErrorCampo::campo, Comparator.nullsFirst(Comparator.<String>naturalOrder()))
            .thenComparing(ErrorCampo::mensaje, Comparator.nullsFirst(Comparator.<String>naturalOrder()));

    private final Clock clock;

    public ManejadorGlobalExcepciones(Clock clock) {
        this.clock = clock;
    }

    // ------------------------------------------------------------------ errores de negocio

    @ExceptionHandler(RecursoNoEncontradoException.class)
    public ResponseEntity<ErrorResponse> recursoNoEncontrado(RecursoNoEncontradoException e, HttpServletRequest request) {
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

    /** La sesión del token se cerró entre el filtro y el servicio (p. ej. otro dispositivo inició sesión). */
    @ExceptionHandler(SesionInvalidaException.class)
    public ResponseEntity<ErrorResponse> sesionInvalida(SesionInvalidaException e, HttpServletRequest request) {
        log.info("{} {} -> 401 {}", request.getMethod(), request.getRequestURI(), e.getMotivo());
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .header(HttpHeaders.WWW_AUTHENTICATE, "Bearer")
                .body(error(e.getMotivo(), e.getMessage(), List.of(), request));
    }

    /** Autenticado, pero sin permiso sobre el recurso (p. ej. pagar con la cuenta de otro cliente). */
    @ExceptionHandler(OperacionNoAutorizadaException.class)
    public ResponseEntity<ErrorResponse> operacionNoAutorizada(OperacionNoAutorizadaException e, HttpServletRequest request) {
        log.warn("{} {} -> 403 {}", request.getMethod(), request.getRequestURI(), e.getTipo());
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(error(e.getTipo(), e.getMessage(), List.of(), request));
    }

    /** Segundo factor no comprobado: desafío vencido o código incorrecto. */
    @ExceptionHandler(NoAutenticadoException.class)
    public ResponseEntity<ErrorResponse> noAutenticado(NoAutenticadoException e, HttpServletRequest request) {
        return negocio(HttpStatus.UNAUTHORIZED, e, request);
    }

    /** El usuario ya tiene una sesión activa: se le dice dónde para que confirme si la cierra. */
    @ExceptionHandler(SesionActivaException.class)
    public ResponseEntity<ErrorResponse> sesionActiva(SesionActivaException e, HttpServletRequest request) {
        log.info("{} {} -> 409 {}", request.getMethod(), request.getRequestURI(), e.getTipo());
        ErrorSesionActivaResponse respuesta = new ErrorSesionActivaResponse();
        respuesta.completar(e.getTipo(), e.getMessage(), List.of(), request.getRequestURI(), OffsetDateTime.now(clock));
        respuesta.setSesionActiva(e.getSesion());
        return ResponseEntity.status(HttpStatus.CONFLICT).body(respuesta);
    }

    /** Límites del segundo factor; {@code Retry-After} solo cuando esperar sirve de algo. */
    @ExceptionHandler(LimiteSolicitudesException.class)
    public ResponseEntity<ErrorResponse> limiteSolicitudes(LimiteSolicitudesException e, HttpServletRequest request) {
        log.info("{} {} -> 429 {}", request.getMethod(), request.getRequestURI(), e.getTipo());
        ResponseEntity.BodyBuilder respuesta = ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS);
        if (e.getSegundosEspera() > 0) {
            respuesta.header(HttpHeaders.RETRY_AFTER, String.valueOf(e.getSegundosEspera()));
        }
        return respuesta.body(error(e.getTipo(), e.getMessage(), List.of(), request));
    }

    @ExceptionHandler(DemasiadosIntentosException.class)
    public ResponseEntity<ErrorResponse> demasiadosIntentos(DemasiadosIntentosException e, HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header(HttpHeaders.RETRY_AFTER, String.valueOf(e.getSegundosEspera()))
                .body(error(e.getTipo(), e.getMessage(), List.of(), request));
    }

    /** Reglas que se validan en el servicio (p. ej. política de contraseña o rango de fechas). */
    @ExceptionHandler(ValidacionException.class)
    public ResponseEntity<ErrorResponse> validacionNegocio(ValidacionException e, HttpServletRequest request) {
        String campo = e instanceof ContrasenaInvalidaException contrasena ? contrasena.getCampo() : null;
        List<ErrorCampo> errores = e.getDetalles().stream().map(detalle -> new ErrorCampo(campo, detalle)).toList();
        return ResponseEntity.badRequest().body(error(e.getTipo(), e.getMessage(), errores, request));
    }

    // ------------------------------------------------------------------ errores en la petición

    /** Bean Validation sobre un DTO recibido con {@code @Valid @RequestBody}: detalle de cada campo inválido. */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> datosInvalidos(MethodArgumentNotValidException e, HttpServletRequest request) {
        List<ErrorCampo> errores = e.getBindingResult().getAllErrors().stream()
                .map(error -> new ErrorCampo(
                        error instanceof FieldError campo ? campo.getField() : error.getObjectName(),
                        error.getDefaultMessage() != null ? error.getDefaultMessage() : "valor no válido"))
                .sorted(ORDEN_ERRORES)
                .toList();
        return ResponseEntity.badRequest().body(error(ERROR_VALIDACION, MENSAJE_DATOS_INVALIDOS, errores, request));
    }

    /**
     * Cuerpo ausente, JSON mal formado, tipos incorrectos o campos que el cliente no puede enviar
     * (los que controla el servidor, como id, fechas o saldo, o campos inexistentes).
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> cuerpoNoLegible(HttpMessageNotReadableException e, HttpServletRequest request) {
        if (e.getCause() instanceof UnrecognizedPropertyException noPermitido) {
            return ResponseEntity.badRequest().body(error("CAMPO_NO_PERMITIDO",
                    "La petición incluye un campo que no se puede enviar en esta operación",
                    List.of(new ErrorCampo(rutaCampo(noPermitido),
                            "no está permitido: lo asigna el servidor o no existe en esta operación")), request));
        }
        if (e.getCause() instanceof MismatchedInputException formato && !formato.getPath().isEmpty()) {
            String detalle = "tiene un formato o tipo de dato no válido";
            if (formato instanceof InvalidFormatException invalido && invalido.getTargetType() != null
                    && invalido.getTargetType().isEnum()) {
                detalle = "valor no válido; valores permitidos: " + Arrays.toString(invalido.getTargetType().getEnumConstants());
            }
            return ResponseEntity.badRequest().body(error(ERROR_VALIDACION, MENSAJE_DATOS_INVALIDOS,
                    List.of(new ErrorCampo(rutaCampo(formato), detalle)), request));
        }
        if (e.getMessage() != null && e.getMessage().startsWith("Required request body is missing")) {
            return ResponseEntity.badRequest().body(error("CUERPO_REQUERIDO",
                    "El cuerpo de la petición es obligatorio; para una consulta sin filtros envíe {}", List.of(), request));
        }
        return ResponseEntity.badRequest().body(error("CUERPO_INVALIDO",
                "El cuerpo de la petición no es un JSON válido", List.of(), request));
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ErrorResponse> formatoNoSoportado(HttpMediaTypeNotSupportedException e, HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.UNSUPPORTED_MEDIA_TYPE).body(error("FORMATO_NO_SOPORTADO",
                "El cuerpo debe enviarse como JSON (Content-Type: application/json)", List.of(), request));
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ErrorResponse> metodoNoPermitido(HttpRequestMethodNotSupportedException e,
                                                           HttpServletRequest request) {
        Set<?> permitidos = e.getSupportedHttpMethods() != null ? e.getSupportedHttpMethods() : Set.of();
        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED)
                .headers(e.getHeaders())
                .body(error("METODO_NO_PERMITIDO", "El método " + e.getMethod() + " no está permitido en esta ruta; "
                        + "métodos permitidos: " + permitidos, List.of(), request));
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ErrorResponse> rutaInexistente(NoResourceFoundException e, HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(error("RUTA_NO_ENCONTRADA",
                "La ruta solicitada no existe; consulte la documentación en /swagger-ui.html", List.of(), request));
    }

    // ------------------------------------------------------------------ errores de persistencia

    /** Respaldo de las validaciones previas cuando dos peticiones simultáneas chocan en la base. */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorResponse> integridad(DataIntegrityViolationException e, HttpServletRequest request) {
        String causa = String.valueOf(e.getMostSpecificCause().getMessage()).toLowerCase(Locale.ROOT);
        log.warn("Violación de integridad en {}: {}", request.getRequestURI(), e.getMostSpecificCause().getClass().getSimpleName());
        for (String[] restriccion : RESTRICCIONES) {
            if (causa.contains(restriccion[0])) {
                return ResponseEntity.status(HttpStatus.CONFLICT).body(error(restriccion[1], restriccion[2], List.of(), request));
            }
        }
        if (causa.contains("ck_")) {
            return ResponseEntity.badRequest().body(error(ERROR_VALIDACION,
                    "Los datos no cumplen las reglas de la base de datos", List.of(), request));
        }
        return ResponseEntity.status(HttpStatus.CONFLICT).body(error("CONFLICTO_DATOS",
                "La operación entra en conflicto con datos existentes", List.of(), request));
    }

    /** Otra operación mantiene bloqueada la misma cuenta o el mismo pago más tiempo del permitido. */
    @ExceptionHandler(PessimisticLockingFailureException.class)
    public ResponseEntity<ErrorResponse> bloqueoOcupado(PessimisticLockingFailureException e, HttpServletRequest request) {
        log.warn("Bloqueo no obtenido en {}: {}", request.getRequestURI(), e.getClass().getSimpleName());
        return ResponseEntity.status(HttpStatus.CONFLICT).body(error("CONFLICTO_CONCURRENCIA",
                "La cuenta está procesando otra operación; intente de nuevo en unos segundos", List.of(), request));
    }

    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    public ResponseEntity<ErrorResponse> concurrencia(ObjectOptimisticLockingFailureException e, HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(error("CONFLICTO_CONCURRENCIA",
                "El registro fue modificado por otra operación; consúltelo de nuevo e intente otra vez", List.of(), request));
    }

    // ------------------------------------------------------------------ integración con GestoPago

    @ExceptionHandler(CatalogoCacheException.class)
    public ResponseEntity<ErrorResponse> catalogoNoDisponible(CatalogoCacheException e, HttpServletRequest request) {
        log.error("No fue posible consultar la caché MongoDB: {}", e.getMessage());
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(error("CATALOGO_NO_DISPONIBLE",
                "No fue posible consultar la caché de productos; intente más tarde", List.of(), request));
    }

    /** Pago con resultado definitivo de "no aplicado" por una falla técnica: el monto ya se reintegró. */
    @ExceptionHandler(PagoNoProcesadoException.class)
    public ResponseEntity<ErrorResponse> pagoNoProcesado(PagoNoProcesadoException e, HttpServletRequest request) {
        log.warn("{} {} -> 502 {}", request.getMethod(), request.getRequestURI(), e.getTipo());
        return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(error(e.getTipo(), e.getMessage(), List.of(), request));
    }

    /** La integración de pagos no está configurada: se responde antes de cobrar. */
    @ExceptionHandler(PagosNoDisponiblesException.class)
    public ResponseEntity<ErrorResponse> pagosNoDisponibles(PagosNoDisponiblesException e, HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .header(HttpHeaders.RETRY_AFTER, "300")
                .body(error(e.getTipo(), e.getMessage(), List.of(), request));
    }

    /** MongoDB no respondió al consultar los códigos postales: el formulario puede capturarlos a mano. */
    @ExceptionHandler(CodigosPostalesNoDisponiblesException.class)
    public ResponseEntity<ErrorResponse> codigosPostalesNoDisponibles(CodigosPostalesNoDisponiblesException e,
                                                                     HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(error(e.getTipo(), e.getMessage(), List.of(), request));
    }

    /** El proveedor de correo no está configurado o falló: el usuario puede reintentar de inmediato. */
    @ExceptionHandler(CorreoNoDisponibleException.class)
    public ResponseEntity<ErrorResponse> correoNoDisponible(CorreoNoDisponibleException e, HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(error(e.getTipo(), e.getMessage(), List.of(), request));
    }

    @ExceptionHandler(GestoPagoTimeoutException.class)
    public ResponseEntity<ErrorResponse> gestoPagoSinRespuesta(GestoPagoTimeoutException e, HttpServletRequest request) {
        return integracion(HttpStatus.GATEWAY_TIMEOUT, "GESTOPAGO_SIN_RESPUESTA",
                "El servicio externo no respondió en el tiempo esperado", e, request);
    }

    /** El proveedor rechazó nuestras credenciales: es un fallo del servicio externo, no del usuario de la API. */
    @ExceptionHandler(GestoPagoAuthenticationException.class)
    public ResponseEntity<ErrorResponse> gestoPagoAutenticacion(GestoPagoAuthenticationException e, HttpServletRequest request) {
        return integracion(HttpStatus.BAD_GATEWAY, "GESTOPAGO_AUTENTICACION",
                "No fue posible autenticar con el servicio externo", e, request);
    }

    @ExceptionHandler(GestoPagoResponseException.class)
    public ResponseEntity<ErrorResponse> gestoPagoRespuestaInvalida(GestoPagoResponseException e, HttpServletRequest request) {
        log.warn("Respuesta no válida de GestoPago: {}", e.getMessage());
        GestoPagoErrorResponse respuesta = new GestoPagoErrorResponse();
        respuesta.completar("GESTOPAGO_RESPUESTA_INVALIDA", "El servicio externo devolvió una respuesta no válida",
                List.of(), request.getRequestURI(), OffsetDateTime.now(clock));
        respuesta.setCodigoProveedor(e.getCodigoProveedor());
        respuesta.setMensajeProveedor(e.getMensajeProveedor());
        return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(respuesta);
    }

    /** Errores de red, 5xx del proveedor y cualquier otro fallo de la integración. */
    @ExceptionHandler(GestoPagoIntegrationException.class)
    public ResponseEntity<ErrorResponse> gestoPagoComunicacion(GestoPagoIntegrationException e, HttpServletRequest request) {
        return integracion(HttpStatus.BAD_GATEWAY, "GESTOPAGO_COMUNICACION",
                "No fue posible completar la consulta al servicio externo", e, request);
    }

    // ------------------------------------------------------------------ red de seguridad

    /** Cualquier error no previsto: se registra con su traza y el cliente recibe un 500 sin detalles internos. */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> errorInterno(Exception e, HttpServletRequest request) {
        if (e instanceof org.springframework.web.ErrorResponse errorSpring) {
            HttpStatus status = HttpStatus.valueOf(errorSpring.getStatusCode().value());
            return ResponseEntity.status(status).body(error("PETICION_NO_VALIDA",
                    "La petición no se pudo procesar: " + status.getReasonPhrase(), List.of(), request));
        }
        log.error("Error no controlado en {} {}", request.getMethod(), request.getRequestURI(), e);
        return ResponseEntity.internalServerError().body(error("ERROR_INTERNO",
                "Error interno al procesar la petición; el detalle quedó registrado en el servidor. Intente más tarde",
                List.of(), request));
    }

    // ------------------------------------------------------------------ utilidades

    private ResponseEntity<ErrorResponse> negocio(HttpStatus status, OnboardingException e, HttpServletRequest request) {
        log.info("{} {} -> {} {}", request.getMethod(), request.getRequestURI(), status.value(), e.getTipo());
        return ResponseEntity.status(status).body(error(e.getTipo(), e.getMessage(), List.of(), request));
    }

    private ResponseEntity<ErrorResponse> integracion(HttpStatus status, String tipo, String mensaje,
                                                      GestoPagoIntegrationException e, HttpServletRequest request) {
        log.warn("Fallo de integración GestoPago ({}): {}", tipo, e.getMessage());
        return ResponseEntity.status(status).body(error(tipo, mensaje, List.of(), request));
    }

    private ErrorResponse error(String tipo, String mensaje, List<ErrorCampo> errores, HttpServletRequest request) {
        return ErrorResponse.de(tipo, mensaje, errores, request.getRequestURI(), OffsetDateTime.now(clock));
    }

    /** Ruta del campo en el JSON, p. ej. {@code datosPersonales.curp} o {@code errores[0].campo}. */
    private static String rutaCampo(MismatchedInputException e) {
        return e.getPath().stream()
                .map(referencia -> referencia.getFieldName() != null
                        ? referencia.getFieldName() : "[" + referencia.getIndex() + "]")
                .reduce((a, b) -> b.startsWith("[") ? a + b : a + "." + b)
                .orElse(null);
    }
}
