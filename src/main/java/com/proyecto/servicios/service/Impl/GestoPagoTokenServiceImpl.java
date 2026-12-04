package com.proyecto.servicios.service.Impl;

import com.proyecto.servicios.client.GestoPagoAuthClient;
import com.proyecto.servicios.entity.gestopago.GestoPagoToken;
import com.proyecto.servicios.mapper.GestoPagoTokenMapper;
import com.proyecto.servicios.model.gestopago.GestoPagoAuthResponse;
import com.proyecto.servicios.repositorys.gestopago.GestoPagoTokenRepository;
import com.proyecto.servicios.service.GestoPagoTokenService;
import feign.FeignException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;

@Service
@Slf4j
public class GestoPagoTokenServiceImpl implements GestoPagoTokenService {

    /** El token del proveedor dura 24 h; se renueva una hora antes. */
    static final Duration VIGENCIA_UTIL = Duration.ofHours(23);

    private final GestoPagoAuthClient gestoPagoAuthClient;
    private final GestoPagoTokenRepository tokenRepository;
    private final GestoPagoTokenMapper tokenMapper;

    @Value("${gestopago.auth.id-distribuidor}")
    private Integer idDistribuidor;

    @Value("${gestopago.auth.codigo-dispositivo}")
    private String codigoDispositivo;

    @Value("${gestopago.auth.password}")
    private String password;

    public GestoPagoTokenServiceImpl(GestoPagoAuthClient gestoPagoAuthClient,
                                     GestoPagoTokenRepository tokenRepository,
                                     GestoPagoTokenMapper tokenMapper) {
        this.gestoPagoAuthClient = gestoPagoAuthClient;
        this.tokenRepository = tokenRepository;
        this.tokenMapper = tokenMapper;
    }

    /**
     * Se ejecuta al arrancar y cada {@code refresh-rate-ms}, pero solo pide un token nuevo cuando no
     * hay credenciales guardadas o el vigente tiene más de {@link #VIGENCIA_UTIL}: el proveedor pide
     * obtener un token al día y puede bloquear la IP si se solicita de más (en Render el servicio se
     * reinicia cada vez que despierta).
     */
    @Override
    @Scheduled(fixedRateString = "${gestopago.auth.refresh-rate-ms:3600000}", initialDelay = 0)
    public void renovarToken() {
        if (!StringUtils.hasText(codigoDispositivo) || !StringUtils.hasText(password)) {
            log.info("Credenciales de GestoPago no configuradas: no se solicita token");
            return;
        }
        Optional<GestoPagoToken> vigente = tokenRepository
                .findByIdDistribuidorAndCodigoDispositivo(idDistribuidor, codigoDispositivo);
        if (vigente.isPresent() && vigente.get().getFechaActualizacion() != null
                && vigente.get().getFechaActualizacion().isAfter(LocalDateTime.now().minus(VIGENCIA_UTIL))) {
            log.debug("El token de GestoPago sigue vigente; no se solicita otro");
            return;
        }
        log.info("Renovando token GestoPago para distribuidor={}", idDistribuidor);
        try {
            GestoPagoAuthResponse response = gestoPagoAuthClient.authenticate(Map.of(
                    "idDistribuidor", idDistribuidor,
                    "codigoDispositivo", codigoDispositivo,
                    "password", password));

            if (response == null || response.getToken() == null) {
                log.error("La respuesta de GestoPago no contiene token");
                return;
            }

            GestoPagoToken tokenEntity = tokenRepository
                    .findByIdDistribuidorAndCodigoDispositivo(idDistribuidor, codigoDispositivo)
                    .map(existing -> {
                        tokenMapper.updateEntity(response, existing);
                        return existing;
                    })
                    .orElseGet(() -> {
                        GestoPagoToken nuevo = tokenMapper.toEntity(response);
                        nuevo.setIdDistribuidor(idDistribuidor);
                        nuevo.setCodigoDispositivo(codigoDispositivo);
                        nuevo.setActivo(true);
                        return nuevo;
                    });

            tokenRepository.save(tokenEntity);
            log.info("Token GestoPago renovado correctamente");

        } catch (Exception e) {
            // Solo el tipo y el status: el mensaje de Feign incluye la URL y el cuerpo de la respuesta.
            Integer status = e instanceof FeignException feign && feign.status() > 0 ? feign.status() : null;
            log.error("Error al renovar token GestoPago ({}{})", e.getClass().getSimpleName(),
                    status == null ? "" : ", HTTP " + status);
        }
    }

    @Override
    public Optional<GestoPagoToken> obtenerTokenActivo(Integer idDistribuidor, String codigoDispositivo) {
        return tokenRepository.findByIdDistribuidorAndCodigoDispositivo(idDistribuidor, codigoDispositivo);
    }
}
