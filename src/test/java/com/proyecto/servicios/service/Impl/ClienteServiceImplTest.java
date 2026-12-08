package com.proyecto.servicios.service.Impl;

import com.proyecto.servicios.config.OnboardingProperties;
import com.proyecto.servicios.entity.onboarding.Cliente;
import com.proyecto.servicios.enums.EstatusCuenta;
import com.proyecto.servicios.enums.Rol;
import com.proyecto.servicios.enums.Sexo;
import com.proyecto.servicios.mapper.ClienteMapper;
import com.proyecto.servicios.model.onboarding.ActualizacionClienteRequest;
import com.proyecto.servicios.model.onboarding.ClienteResponse;
import com.proyecto.servicios.model.onboarding.ConsultaClientesRequest;
import com.proyecto.servicios.model.onboarding.CuentaResponse;
import com.proyecto.servicios.model.onboarding.RegistroClienteResponse;
import com.proyecto.servicios.model.onboarding.UsuarioResponse;
import com.proyecto.servicios.onboarding.DatosPrueba;
import com.proyecto.servicios.repositorys.onboarding.ClienteRepository;
import com.proyecto.servicios.security.UsuarioAutenticado;
import com.proyecto.servicios.service.CuentaService;
import com.proyecto.servicios.service.UsuarioService;
import com.proyecto.servicios.service.exception.ClienteInactivoException;
import com.proyecto.servicios.service.exception.ClienteNoEncontradoException;
import com.proyecto.servicios.service.exception.ClienteYaRegistradoException;
import com.proyecto.servicios.service.exception.ContrasenaInvalidaException;
import com.proyecto.servicios.service.exception.CorreoDuplicadoException;
import com.proyecto.servicios.service.exception.CurpDuplicadaException;
import com.proyecto.servicios.service.exception.OperacionNoAutorizadaException;
import com.proyecto.servicios.service.exception.RfcDuplicadoException;
import com.proyecto.servicios.service.exception.ValidacionException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ClienteServiceImplTest {

    private static final UsuarioAutenticado EJECUTIVO =
            new UsuarioAutenticado(1, null, "ejecutivo@banco.test", Rol.EJECUTIVO);


    private static final Instant AHORA = Instant.parse("2026-12-01T18:00:00Z");
    private static final BigDecimal SALDO_INICIAL = new BigDecimal("0.00");

    @Mock
    private ClienteRepository clienteRepository;
    @Mock
    private CuentaService cuentaService;
    @Mock
    private UsuarioService usuarioService;

    private ClienteServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new ClienteServiceImpl(clienteRepository, new ClienteMapper(), cuentaService, usuarioService,
                new OnboardingProperties(SALDO_INICIAL, "America/Mexico_City"), Clock.fixed(AHORA, ZoneOffset.UTC));
    }

    @Test
    void registrarCreaClienteNormalizadoCuentaYUsuarioEnUnaOperacion() {
        when(clienteRepository.buscarIdPorCurp(DatosPrueba.CURP)).thenReturn(Optional.empty());
        when(clienteRepository.buscarIdPorRfc(DatosPrueba.RFC)).thenReturn(Optional.empty());
        CuentaResponse cuenta = new CuentaResponse(10L, "1234567897", 1, SALDO_INICIAL, EstatusCuenta.ACTIVA, null, null);
        UsuarioResponse usuario = new UsuarioResponse(20, 1, Rol.CLIENTE, DatosPrueba.CORREO, true, null, null, null);
        when(cuentaService.abrirCuenta(any(Cliente.class), eq(SALDO_INICIAL))).thenReturn(cuenta);
        when(usuarioService.crearParaCliente(any(Cliente.class), eq(DatosPrueba.PASSWORD))).thenReturn(usuario);

        RegistroClienteResponse respuesta = service.registrar(DatosPrueba.registro());

        ArgumentCaptor<Cliente> guardado = ArgumentCaptor.forClass(Cliente.class);
        verify(clienteRepository).save(guardado.capture());
        assertThat(guardado.getValue().getNombre()).isEqualTo("JOSE");
        assertThat(guardado.getValue().getApellidoPaterno()).isEqualTo("PEREZ");
        assertThat(guardado.getValue().getDomicilio().getCliente()).isSameAs(guardado.getValue());
        assertThat(guardado.getValue().isActivo()).isTrue();
        assertThat(respuesta.cuenta()).isSameAs(cuenta);
        assertThat(respuesta.usuario()).isSameAs(usuario);
        assertThat(respuesta.cliente().datosPersonales().curp()).isEqualTo(DatosPrueba.CURP);
    }

    @Test
    void registrarConContrasenaInvalidaNoEscribeNada() {
        doThrow(new ContrasenaInvalidaException(List.of("Debe tener al menos 8 caracteres")))
                .when(usuarioService).validarContrasena(DatosPrueba.PASSWORD);

        assertThatThrownBy(() -> service.registrar(DatosPrueba.registro())).isInstanceOf(ContrasenaInvalidaException.class);
        verify(clienteRepository, never()).save(any());
    }

    @Test
    void registrarConCurpYRfcDelMismoClienteIndicaClienteYaRegistrado() {
        when(clienteRepository.buscarIdPorCurp(DatosPrueba.CURP)).thenReturn(Optional.of(5));
        when(clienteRepository.buscarIdPorRfc(DatosPrueba.RFC)).thenReturn(Optional.of(5));

        assertThatThrownBy(() -> service.registrar(DatosPrueba.registro()))
                .isExactlyInstanceOf(ClienteYaRegistradoException.class);
        verify(clienteRepository, never()).save(any());
    }

    @Test
    void registrarConCurpDuplicada() {
        when(clienteRepository.buscarIdPorCurp(DatosPrueba.CURP)).thenReturn(Optional.of(5));
        when(clienteRepository.buscarIdPorRfc(DatosPrueba.RFC)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.registrar(DatosPrueba.registro())).isInstanceOf(CurpDuplicadaException.class);
    }

    @Test
    void registrarConRfcDuplicado() {
        when(clienteRepository.buscarIdPorCurp(DatosPrueba.CURP)).thenReturn(Optional.empty());
        when(clienteRepository.buscarIdPorRfc(DatosPrueba.RFC)).thenReturn(Optional.of(7));

        assertThatThrownBy(() -> service.registrar(DatosPrueba.registro())).isInstanceOf(RfcDuplicadoException.class);
    }

    @Test
    void registrarConCorreoEnUsoPorOtroUsuario() {
        when(clienteRepository.buscarIdPorCurp(DatosPrueba.CURP)).thenReturn(Optional.empty());
        when(clienteRepository.buscarIdPorRfc(DatosPrueba.RFC)).thenReturn(Optional.empty());
        when(clienteRepository.existsByCorreo(DatosPrueba.CORREO)).thenReturn(false);
        when(usuarioService.correoEnUso(DatosPrueba.CORREO, null)).thenReturn(true);

        assertThatThrownBy(() -> service.registrar(DatosPrueba.registro())).isInstanceOf(CorreoDuplicadoException.class);
        verify(clienteRepository, never()).save(any());
    }

    @Test
    void registrarNormalizaElCorreoAntesDeValidarUnicidad() {
        when(clienteRepository.buscarIdPorCurp(DatosPrueba.CURP)).thenReturn(Optional.empty());
        when(clienteRepository.buscarIdPorRfc(DatosPrueba.RFC)).thenReturn(Optional.empty());
        when(clienteRepository.existsByCorreo(DatosPrueba.CORREO)).thenReturn(true);

        var request = DatosPrueba.registro("pelj900515hdfrpn07", "pelj900515ab1", "  Juan.Perez@Correo.COM ",
                LocalDate.of(1990, 5, 15));

        assertThatThrownBy(() -> service.registrar(request)).isInstanceOf(CorreoDuplicadoException.class);
    }

    @Test
    void actualizarClienteInexistenteEsNoEncontrado() {
        when(clienteRepository.findById(99)).thenReturn(Optional.empty());
        var cambio = new ActualizacionClienteRequest(99, null, null, null, null, false, null);

        assertThatThrownBy(() -> service.actualizar(cambio, EJECUTIVO))
                .isInstanceOf(ClienteNoEncontradoException.class)
                .hasMessageContaining("id 99");
    }

    @Test
    void consultarSinPaginacionUsaLaPrimeraPaginaDeVeinteOrdenadaPorId() {
        when(clienteRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(DatosPrueba.cliente(1))));

        var resultado = service.consultar(consulta(null, null, null, null), EJECUTIVO);

        ArgumentCaptor<Pageable> paginacion = ArgumentCaptor.forClass(Pageable.class);
        verify(clienteRepository).findAll(any(Specification.class), paginacion.capture());
        assertThat(paginacion.getValue().getPageNumber()).isZero();
        assertThat(paginacion.getValue().getPageSize()).isEqualTo(20);
        assertThat(paginacion.getValue().getSort()).isEqualTo(Sort.by("id"));
        assertThat(resultado.contenido()).extracting(ClienteResponse::id).containsExactly(1);
    }

    @Test
    void consultarRespetaLaPaginacionSolicitada() {
        when(clienteRepository.findAll(any(Specification.class), any(Pageable.class))).thenReturn(Page.empty());

        service.consultar(consulta(null, null, 2, 5), EJECUTIVO);

        ArgumentCaptor<Pageable> paginacion = ArgumentCaptor.forClass(Pageable.class);
        verify(clienteRepository).findAll(any(Specification.class), paginacion.capture());
        assertThat(paginacion.getValue().getPageNumber()).isEqualTo(2);
        assertThat(paginacion.getValue().getPageSize()).isEqualTo(5);
    }

    @Test
    void consultarRechazaRangoDeFechasInvertido() {
        var invertido = consulta(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 11, 1), null, null);

        assertThatThrownBy(() -> service.consultar(invertido, EJECUTIVO)).isInstanceOf(ValidacionException.class);
        verify(clienteRepository, never()).findAll(any(Specification.class), any(Pageable.class));
    }

    private static ConsultaClientesRequest consulta(LocalDate desde, LocalDate hasta, Integer pagina, Integer tamanio) {
        return new ConsultaClientesRequest(null, null, null, null, null, null, null, null, null, desde, hasta, pagina, tamanio);
    }

    @Test
    void unClienteSoloPuedeModificarSusPropiosDatosYNoDarseDeBaja() {
        UsuarioAutenticado cliente = new UsuarioAutenticado(20, 1, DatosPrueba.CORREO, Rol.CLIENTE);
        ActualizacionClienteRequest ajeno = new ActualizacionClienteRequest(2, null,
                new ActualizacionClienteRequest.Contacto(null, "5511112222", null), null, null, null, null);
        ActualizacionClienteRequest baja = new ActualizacionClienteRequest(1, null, null, null, null, false, null);

        assertThatThrownBy(() -> service.actualizar(ajeno, cliente))
                .isInstanceOf(OperacionNoAutorizadaException.class)
                .hasMessage("Solo puede modificar sus propios datos");
        assertThatThrownBy(() -> service.actualizar(baja, cliente))
                .isInstanceOf(OperacionNoAutorizadaException.class)
                .hasMessageContaining("Solo un ejecutivo");
        verifyNoInteractions(clienteRepository);
    }

    @Test
    void actualizarSinCambiosEsErrorDeValidacion() {
        ActualizacionClienteRequest vacia = new ActualizacionClienteRequest(1, null, null, null, null, null, null);

        assertThatThrownBy(() -> service.actualizar(vacia, EJECUTIVO)).isInstanceOf(ValidacionException.class);
    }

    @Test
    void bajaLogicaInactivaClienteCuentasYUsuario() {
        Cliente cliente = DatosPrueba.cliente(1);
        when(clienteRepository.findById(1)).thenReturn(Optional.of(cliente));

        var respuesta = service.actualizar(new ActualizacionClienteRequest(1, null, null, null, null, false, null), EJECUTIVO);

        assertThat(cliente.isActivo()).isFalse();
        assertThat(cliente.getFechaBaja()).isEqualTo(OffsetDateTime.ofInstant(AHORA, ZoneOffset.UTC));
        assertThat(respuesta.activo()).isFalse();
        verify(cuentaService).inactivarCuentasDeCliente(1);
        verify(usuarioService).sincronizarConCliente(cliente);
    }

    @Test
    void reactivarClienteLimpiaFechaDeBaja() {
        Cliente cliente = DatosPrueba.cliente(1);
        cliente.darDeBaja(OffsetDateTime.now());
        when(clienteRepository.findById(1)).thenReturn(Optional.of(cliente));

        service.actualizar(new ActualizacionClienteRequest(1, null, null, null, null, true, null), EJECUTIVO);

        assertThat(cliente.isActivo()).isTrue();
        assertThat(cliente.getFechaBaja()).isNull();
        verify(cuentaService, never()).inactivarCuentasDeCliente(any());
        verify(usuarioService).sincronizarConCliente(cliente);
    }

    @Test
    void noSePuedenModificarDatosDeUnClienteDadoDeBaja() {
        Cliente cliente = DatosPrueba.cliente(1);
        cliente.darDeBaja(OffsetDateTime.now());
        when(clienteRepository.findById(1)).thenReturn(Optional.of(cliente));
        var cambio = new ActualizacionClienteRequest(1, null, null, null,
                new ActualizacionClienteRequest.InformacionLaboral("Contador", null, null), null, null);

        assertThatThrownBy(() -> service.actualizar(cambio, EJECUTIVO)).isInstanceOf(ClienteInactivoException.class);
    }

    @Test
    void actualizarCorreoAUnoEnUsoEsConflicto() {
        Cliente cliente = DatosPrueba.cliente(1);
        when(clienteRepository.findById(1)).thenReturn(Optional.of(cliente));
        when(clienteRepository.existsByCorreoAndIdNot("otro@correo.com", 1)).thenReturn(true);
        var cambio = new ActualizacionClienteRequest(1, null,
                new ActualizacionClienteRequest.Contacto("Otro@Correo.com", null, null), null, null, null, null);

        assertThatThrownBy(() -> service.actualizar(cambio, EJECUTIVO)).isInstanceOf(CorreoDuplicadoException.class);
        assertThat(cliente.getCorreo()).isEqualTo(DatosPrueba.CORREO);
    }

    @Test
    void actualizacionParcialSoloCambiaLoEnviadoYSincronizaElCorreoDelUsuario() {
        Cliente cliente = DatosPrueba.cliente(1);
        cliente.setSegundoNombre("CARLOS");
        when(clienteRepository.findById(1)).thenReturn(Optional.of(cliente));
        when(clienteRepository.existsByCorreoAndIdNot(anyString(), eq(1))).thenReturn(false);
        when(usuarioService.correoEnUso("nuevo@correo.com", 1)).thenReturn(false);
        var cambio = new ActualizacionClienteRequest(1, 
                new ActualizacionClienteRequest.DatosPersonales(null, "", null, null, null, null, null, null, null, null),
                new ActualizacionClienteRequest.Contacto("nuevo@correo.com", null, null),
                new ActualizacionClienteRequest.Domicilio(null, null, null, null, null, null, "06600", null),
                null, null, null);

        service.actualizar(cambio, EJECUTIVO);

        assertThat(cliente.getSegundoNombre()).isNull();
        assertThat(cliente.getCorreo()).isEqualTo("nuevo@correo.com");
        assertThat(cliente.getDomicilio().getCodigoPostal()).isEqualTo("06600");
        assertThat(cliente.getNombre()).isEqualTo("JOSE");
        assertThat(cliente.getCurp()).isEqualTo(DatosPrueba.CURP);
        verify(usuarioService).sincronizarConCliente(cliente);
        verify(clienteRepository).saveAndFlush(cliente);
    }

    // ------------------------------------------------------------------ coherencia con la CURP guardada

    @Test
    void actualizarFechaQueNoCoincideConLaCurpGuardadaEsErrorDeValidacion() {
        when(clienteRepository.findById(1)).thenReturn(Optional.of(DatosPrueba.cliente(1)));
        var cambio = new ActualizacionClienteRequest(1,
                new ActualizacionClienteRequest.DatosPersonales(null, null, null, null, LocalDate.of(1991, 1, 1),
                        null, null, null, null, null),
                null, null, null, null, null);

        assertThatThrownBy(() -> service.actualizar(cambio, EJECUTIVO))
                .isInstanceOf(ValidacionException.class)
                .hasMessageContaining("CURP");
        verify(clienteRepository, never()).saveAndFlush(any());
    }

    @Test
    void actualizarSexoQueNoCoincideConLaCurpGuardadaEsErrorDeValidacion() {
        when(clienteRepository.findById(1)).thenReturn(Optional.of(DatosPrueba.cliente(1)));
        var cambio = new ActualizacionClienteRequest(1,
                new ActualizacionClienteRequest.DatosPersonales(null, null, null, null, null, Sexo.M, null, null,
                        null, null),
                null, null, null, null, null);

        assertThatThrownBy(() -> service.actualizar(cambio, EJECUTIVO))
                .isInstanceOf(ValidacionException.class)
                .hasMessageContaining("sexo");
        verify(clienteRepository, never()).saveAndFlush(any());
    }

    @Test
    void actualizarFechaYSexoQueCoincidenConLaCurpSeAplica() {
        Cliente cliente = DatosPrueba.cliente(1);
        when(clienteRepository.findById(1)).thenReturn(Optional.of(cliente));
        var cambio = new ActualizacionClienteRequest(1,
                new ActualizacionClienteRequest.DatosPersonales(null, null, null, null, LocalDate.of(1990, 5, 15),
                        Sexo.H, null, null, null, null),
                null, null, null, null, null);

        service.actualizar(cambio, EJECUTIVO);

        verify(clienteRepository).saveAndFlush(cliente);
    }
}
