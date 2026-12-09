package com.proyecto.servicios.service.seguridad;

import com.proyecto.servicios.config.OnboardingProperties;
import com.proyecto.servicios.entity.onboarding.Usuario;
import com.proyecto.servicios.entity.seguridad.DispositivoRecordado;
import com.proyecto.servicios.enums.Plataforma;
import com.proyecto.servicios.onboarding.DatosPrueba;
import com.proyecto.servicios.repositorys.seguridad.DispositivoRecordadoRepository;
import com.proyecto.servicios.service.seguridad.DispositivoRecordadoService.LlaveEmitida;
import com.proyecto.servicios.soporte.RelojMutable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.AdditionalAnswers.returnsFirstArg;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DispositivoRecordadoServiceTest {

    /** 23:59:59 del 9 de diciembre en la Ciudad de México (UTC-6). */
    private final RelojMutable reloj = new RelojMutable(Instant.parse("2026-12-10T05:59:59Z"));

    @Mock
    private DispositivoRecordadoRepository repositorio;

    private DispositivoRecordadoService service;
    private Usuario usuario;

    @BeforeEach
    void setUp() {
        service = new DispositivoRecordadoService(repositorio,
                new OnboardingProperties(BigDecimal.ZERO, "America/Mexico_City"), reloj);
        usuario = DatosPrueba.usuario(DatosPrueba.cliente(1), "hash");
        lenient().when(repositorio.save(any())).then(returnsFirstArg());
    }

    @Test
    void emitirGuardaSoloLaHuellaYDevuelveUnaLlaveDe43Caracteres() {
        LlaveEmitida emitida = service.emitir(usuario, Plataforma.WEB, "Chrome en Windows");

        ArgumentCaptor<DispositivoRecordado> guardado = ArgumentCaptor.forClass(DispositivoRecordado.class);
        verify(repositorio).save(guardado.capture());
        assertThat(emitida.llave()).hasSize(43).matches("[A-Za-z0-9_-]+");
        assertThat(guardado.getValue().getHashLlave())
                .hasSize(64)
                .isEqualTo(DispositivoRecordadoService.huella(emitida.llave()))
                .isNotEqualTo(emitida.llave());
        assertThat(guardado.getValue().getUsuario()).isSameAs(usuario);
        assertThat(guardado.getValue().getPlataforma()).isEqualTo(Plataforma.WEB);
        assertThat(guardado.getValue().getDescripcionDispositivo()).isEqualTo("Chrome en Windows");
    }

    @Test
    void cadaLlaveEmitidaEsDistinta() {
        assertThat(service.emitir(usuario, Plataforma.WEB, null).llave())
                .isNotEqualTo(service.emitir(usuario, Plataforma.WEB, null).llave());
    }

    @Test
    void emitirBorraLaLlaveAnteriorDeLaMismaPlataforma() {
        service.emitir(usuario, Plataforma.MOVIL, null);

        InOrder orden = inOrder(repositorio);
        orden.verify(repositorio).borrarDeUsuarioEnPlataforma(usuario.getId(), Plataforma.MOVIL);
        orden.verify(repositorio).save(any());
    }

    @Test
    void laLlaveVenceALaMedianocheDeMexico() {
        LlaveEmitida emitida = service.emitir(usuario, Plataforma.WEB, null);

        assertThat(emitida.vence().toInstant()).isEqualTo(Instant.parse("2026-12-10T06:00:00Z"));
    }

    @Test
    void aLaMedianocheYaNoSeReconoce() {
        String llave = "llave-de-prueba";
        DispositivoRecordado recordado = DispositivoRecordado.crear(usuario, Plataforma.WEB, null,
                DispositivoRecordadoService.huella(llave), OffsetDateTime.parse("2026-12-09T10:00:00-06:00"),
                OffsetDateTime.parse("2026-12-10T00:00:00-06:00"));
        when(repositorio.findByHashLlave(DispositivoRecordadoService.huella(llave))).thenReturn(Optional.of(recordado));

        assertThat(service.reconoce(usuario, Plataforma.WEB, llave)).isTrue();
        reloj.avanzar(java.time.Duration.ofSeconds(1));
        assertThat(service.reconoce(usuario, Plataforma.WEB, llave)).isFalse();
    }

    @Test
    void noReconoceOtraPlataformaNiOtroUsuarioNiUnaLlaveDesconocida() {
        String llave = "llave-de-prueba";
        DispositivoRecordado recordado = DispositivoRecordado.crear(usuario, Plataforma.WEB, null,
                DispositivoRecordadoService.huella(llave), OffsetDateTime.parse("2026-12-09T10:00:00-06:00"),
                OffsetDateTime.parse("2026-12-10T00:00:00-06:00"));
        lenient().when(repositorio.findByHashLlave(anyString())).thenReturn(Optional.empty());
        lenient().when(repositorio.findByHashLlave(DispositivoRecordadoService.huella(llave)))
                .thenReturn(Optional.of(recordado));
        Usuario otro = DatosPrueba.usuario(DatosPrueba.cliente(2), "hash");
        otro.setId(21);

        assertThat(service.reconoce(usuario, Plataforma.MOVIL, llave)).isFalse();
        assertThat(service.reconoce(otro, Plataforma.WEB, llave)).isFalse();
        assertThat(service.reconoce(usuario, Plataforma.WEB, "otra-llave")).isFalse();
        assertThat(service.reconoce(usuario, Plataforma.WEB, "")).isFalse();
        assertThat(service.reconoce(usuario, Plataforma.WEB, null)).isFalse();
    }

    @Test
    void olvidarTodosBorraLasLlavesDelUsuario() {
        service.olvidarTodos(usuario.getId());

        verify(repositorio).borrarDeUsuario(usuario.getId());
    }

    @Test
    void elToStringDeLaLlaveEmitidaNoLaMuestra() {
        LlaveEmitida emitida = service.emitir(usuario, Plataforma.WEB, null);

        assertThat(emitida.toString()).doesNotContain(emitida.llave());
    }
}
