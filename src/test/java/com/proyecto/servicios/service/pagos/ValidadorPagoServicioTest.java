package com.proyecto.servicios.service.pagos;

import com.proyecto.servicios.model.pagos.PagoServicioRequest;
import com.proyecto.servicios.repositorys.catalogo.CatalogoProductoRepository;
import com.proyecto.servicios.service.exception.CatalogoCacheException;
import com.proyecto.servicios.service.exception.LimiteExcedidoException;
import com.proyecto.servicios.service.exception.MontoInvalidoException;
import com.proyecto.servicios.service.exception.ProductoNoDisponibleException;
import com.proyecto.servicios.service.exception.ValidacionException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataAccessResourceFailureException;

import java.math.BigDecimal;
import java.util.Optional;

import static com.proyecto.servicios.service.pagos.DatosPago.CLAVE;
import static com.proyecto.servicios.service.pagos.DatosPago.NUMERO_CUENTA;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ValidadorPagoServicioTest {

    @Mock
    private CatalogoProductoRepository catalogoRepository;

    private ValidadorPagoServicio validador;

    @BeforeEach
    void setUp() {
        validador = new ValidadorPagoServicio(catalogoRepository, DatosPago.propiedades());
    }

    @Test
    void pagoDeServicioSumaLaComisionDelCatalogoYEnviaElTelefonoFijo() {
        when(catalogoRepository.findFirstByIdServicioAndIdProducto(76, 205)).thenReturn(Optional.of(DatosPago.productoServicio()));

        PagoCotizado cotizado = validador.validar(DatosPago.solicitudServicio("601.99"));

        assertThat(cotizado.monto()).isEqualByComparingTo("601.99");
        assertThat(cotizado.comision()).isEqualByComparingTo("10.00");
        assertThat(cotizado.total()).isEqualByComparingTo("611.99");
        assertThat(cotizado.telefonoEnvio()).isEqualTo("1111111111");
        assertThat(cotizado.referencia()).isEqualTo("25720381");
        assertThat(cotizado.ventanaDuplicado()).hasHours(24);
    }

    @Test
    void pagoDeServicioExigeReferenciaYNoAceptaTelefono() {
        when(catalogoRepository.findFirstByIdServicioAndIdProducto(76, 205)).thenReturn(Optional.of(DatosPago.productoServicio()));
        PagoServicioRequest sinReferencia = new PagoServicioRequest(CLAVE, NUMERO_CUENTA, 76, 205, null, "5512345678",
                new BigDecimal("100.00"));

        assertThatThrownBy(() -> validador.validar(sinReferencia))
                .isInstanceOf(ValidacionException.class)
                .satisfies(e -> assertThat(((ValidacionException) e).getDetalles()).containsExactly(
                        "referencia: es obligatoria para pagos de servicio",
                        "telefono: no aplica a pagos de servicio"));
    }

    @Test
    void recargaConMontoManipuladoSeRechaza() {
        when(catalogoRepository.findFirstByIdServicioAndIdProducto(133, 582)).thenReturn(Optional.of(DatosPago.productoRecarga()));

        assertThatThrownBy(() -> validador.validar(DatosPago.solicitudRecarga("5555555551", "1.00")))
                .isInstanceOf(MontoInvalidoException.class)
                .hasMessageContaining("10.00");
    }

    @Test
    void recargaValidaUsaElPrecioDelCatalogoSinComisionYElTelefonoDelCliente() {
        when(catalogoRepository.findFirstByIdServicioAndIdProducto(133, 582)).thenReturn(Optional.of(DatosPago.productoRecarga()));

        PagoCotizado cotizado = validador.validar(DatosPago.solicitudRecarga("5555555551", "10"));

        assertThat(cotizado.total()).isEqualByComparingTo("10.00");
        assertThat(cotizado.comision()).isEqualByComparingTo("0");
        assertThat(cotizado.telefonoEnvio()).isEqualTo("5555555551");
        assertThat(cotizado.ventanaDuplicado()).hasMinutes(15);
    }

    @Test
    void recargaSinTelefonoSeRechaza() {
        when(catalogoRepository.findFirstByIdServicioAndIdProducto(133, 582)).thenReturn(Optional.of(DatosPago.productoRecarga()));

        assertThatThrownBy(() -> validador.validar(DatosPago.solicitudRecarga(null, "10.00")))
                .isInstanceOf(ValidacionException.class);
    }

    @Test
    void productoCanjeableEnviaElTelefonoFijoConAlmohadilla() {
        when(catalogoRepository.findFirstByIdServicioAndIdProducto(178, 7030)).thenReturn(Optional.of(DatosPago.productoCanjeable()));
        PagoServicioRequest solicitud = new PagoServicioRequest(CLAVE, NUMERO_CUENTA, 178, 7030, null, null,
                new BigDecimal("300.00"));

        assertThat(validador.validar(solicitud).telefonoEnvio()).isEqualTo("#1111111111");
    }

    @Test
    void productoInexistenteOTipoNoSoportado() {
        when(catalogoRepository.findFirstByIdServicioAndIdProducto(76, 205)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> validador.validar(DatosPago.solicitudServicio("10.00")))
                .isInstanceOf(ProductoNoDisponibleException.class)
                .hasMessageContaining("no existe en el catálogo");

        when(catalogoRepository.findFirstByIdServicioAndIdProducto(76, 205))
                .thenReturn(Optional.of(DatosPago.producto(76, 205, 4, 5, "0", "b")));
        assertThatThrownBy(() -> validador.validar(DatosPago.solicitudServicio("10.00")))
                .isInstanceOf(ProductoNoDisponibleException.class)
                .hasMessageContaining("no se puede pagar por este medio");
    }

    @Test
    void totalMayorAlMaximoPorOperacion() {
        when(catalogoRepository.findFirstByIdServicioAndIdProducto(76, 205)).thenReturn(Optional.of(DatosPago.productoServicio()));

        assertThatThrownBy(() -> validador.validar(DatosPago.solicitudServicio("9995.00")))
                .isInstanceOf(LimiteExcedidoException.class)
                .hasMessageContaining("10000.00");
    }

    @Test
    void catalogoNoDisponibleNoPermiteCobrar() {
        when(catalogoRepository.findFirstByIdServicioAndIdProducto(76, 205))
                .thenThrow(new DataAccessResourceFailureException("Mongo caído"));

        assertThatThrownBy(() -> validador.validar(DatosPago.solicitudServicio("10.00")))
                .isInstanceOf(CatalogoCacheException.class);
    }
}
