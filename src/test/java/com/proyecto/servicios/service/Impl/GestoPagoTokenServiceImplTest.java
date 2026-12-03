package com.proyecto.servicios.service.Impl;

import com.proyecto.servicios.client.GestoPagoAuthClient;
import com.proyecto.servicios.entity.gestopago.GestoPagoToken;
import com.proyecto.servicios.mapper.GestoPagoTokenMapper;
import com.proyecto.servicios.model.gestopago.GestoPagoAuthResponse;
import com.proyecto.servicios.repositorys.gestopago.GestoPagoTokenRepository;
import feign.FeignException;
import feign.Request;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** El proveedor pide obtener un solo token al día: solo se solicita cuando no hay uno vigente. */
@ExtendWith(MockitoExtension.class)
class GestoPagoTokenServiceImplTest {

    @Mock
    private GestoPagoAuthClient authClient;
    @Mock
    private GestoPagoTokenRepository tokenRepository;
    @Mock
    private GestoPagoTokenMapper tokenMapper;

    private GestoPagoTokenServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new GestoPagoTokenServiceImpl(authClient, tokenRepository, tokenMapper);
        ReflectionTestUtils.setField(service, "idDistribuidor", 7);
        ReflectionTestUtils.setField(service, "codigoDispositivo", "DISP-1");
        ReflectionTestUtils.setField(service, "password", "clave-de-prueba");
    }

    @Test
    void conUnTokenRecienteNoLlamaAlProveedor() {
        when(tokenRepository.findByIdDistribuidorAndCodigoDispositivo(7, "DISP-1"))
                .thenReturn(Optional.of(token(LocalDateTime.now().minusHours(2))));

        service.renovarToken();

        verify(authClient, never()).authenticate(any());
    }

    @Test
    void sinTokenOConUnoViejoLoSolicitaConLasCredencialesEnElCuerpo() {
        when(tokenRepository.findByIdDistribuidorAndCodigoDispositivo(7, "DISP-1"))
                .thenReturn(Optional.of(token(LocalDateTime.now().minusHours(24))));
        GestoPagoAuthResponse respuesta = new GestoPagoAuthResponse();
        respuesta.setToken("nuevo");
        when(authClient.authenticate(any())).thenReturn(respuesta);

        service.renovarToken();

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<String, ?>> credenciales = ArgumentCaptor.forClass(Map.class);
        verify(authClient).authenticate(credenciales.capture());
        assertThat(Map.<String, Object>copyOf(credenciales.getValue())).isEqualTo(Map.of(
                "idDistribuidor", 7, "codigoDispositivo", "DISP-1", "password", "clave-de-prueba"));
        verify(tokenRepository).save(any());
    }

    @Test
    void sinCredencialesConfiguradasNoLlamaAlProveedor() {
        ReflectionTestUtils.setField(service, "password", "");

        service.renovarToken();

        verify(authClient, never()).authenticate(any());
    }

    @Test
    void unErrorDelProveedorNoDetieneLaAplicacion() {
        when(tokenRepository.findByIdDistribuidorAndCodigoDispositivo(7, "DISP-1")).thenReturn(Optional.empty());
        Request peticion = Request.create(Request.HttpMethod.POST, "https://gestopago.test/authenticate/", Map.of(),
                new byte[0], StandardCharsets.UTF_8, null);
        when(authClient.authenticate(any())).thenThrow(FeignException.errorStatus("authenticate",
                feign.Response.builder().status(403).reason("x").request(peticion).headers(Map.of())
                        .body("{}", StandardCharsets.UTF_8).build()));

        assertThatCode(() -> service.renovarToken()).doesNotThrowAnyException();
        verify(tokenRepository, never()).save(any());
    }

    private static GestoPagoToken token(LocalDateTime actualizado) {
        GestoPagoToken token = new GestoPagoToken();
        token.setToken("vigente");
        token.setFechaActualizacion(actualizado);
        return token;
    }
}
