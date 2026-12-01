package com.proyecto.servicios.security;

import com.proyecto.servicios.config.SeguridadProperties;
import com.proyecto.servicios.service.exception.DemasiadosIntentosException;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Protección contra fuerza bruta en el login: tras {@code maxIntentos} fallos de un mismo correo
 * dentro de la ventana configurada, ese correo queda bloqueado durante el mismo tiempo.
 *
 * <p>El estado vive en memoria, suficiente para una sola instancia (el despliegue en Render). Con
 * varias instancias habría que moverlo a un almacén compartido (Redis o la base de datos).</p>
 */
@Component
public class ControlIntentosLogin {

    /** Tamaño a partir del cual se purgan entradas vencidas, para acotar la memoria. */
    static final int LIMITE_ENTRADAS = 10_000;

    private final Map<String, Registro> registros = new ConcurrentHashMap<>();
    private final int maxIntentos;
    private final Duration bloqueo;
    private final Clock clock;

    public ControlIntentosLogin(SeguridadProperties seguridadProperties, Clock clock) {
        this.maxIntentos = seguridadProperties.login().maxIntentos();
        this.bloqueo = seguridadProperties.login().bloqueo();
        this.clock = clock;
    }

    /** @throws DemasiadosIntentosException si el correo está bloqueado */
    public void verificarPermitido(String correo) {
        Registro registro = registros.get(correo);
        Instant ahora = clock.instant();
        if (registro != null && registro.bloqueadoHasta() != null && ahora.isBefore(registro.bloqueadoHasta())) {
            long segundos = Math.max(1, Duration.between(ahora, registro.bloqueadoHasta()).toSeconds());
            throw new DemasiadosIntentosException(segundos);
        }
    }

    public void registrarFallo(String correo) {
        Instant ahora = clock.instant();
        if (registros.size() >= LIMITE_ENTRADAS) {
            registros.values().removeIf(registro -> registro.vencido(ahora, bloqueo));
        }
        registros.compute(correo, (clave, registro) -> {
            if (registro == null || registro.vencido(ahora, bloqueo)) {
                return Registro.primerFallo(ahora, maxIntentos, bloqueo);
            }
            int fallos = registro.fallos() + 1;
            Instant bloqueadoHasta = fallos >= maxIntentos ? ahora.plus(bloqueo) : null;
            return new Registro(fallos, registro.inicio(), bloqueadoHasta);
        });
    }

    public void reiniciar(String correo) {
        registros.remove(correo);
    }

    private record Registro(int fallos, Instant inicio, Instant bloqueadoHasta) {

        static Registro primerFallo(Instant ahora, int maxIntentos, Duration bloqueo) {
            return new Registro(1, ahora, maxIntentos <= 1 ? ahora.plus(bloqueo) : null);
        }

        /** Sin bloqueo vigente y fuera de la ventana de conteo. */
        boolean vencido(Instant ahora, Duration bloqueo) {
            boolean bloqueoTerminado = bloqueadoHasta == null || !ahora.isBefore(bloqueadoHasta);
            return bloqueoTerminado && !ahora.isBefore(inicio.plus(bloqueo));
        }
    }
}
