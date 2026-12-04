package com.proyecto.servicios.onboarding;

import com.jayway.jsonpath.JsonPath;
import com.proyecto.servicios.model.onboarding.AbonoRequest;
import com.proyecto.servicios.soporte.PruebaIntegracion;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AbonosIntegrationTest extends PruebaIntegracion {

    private String numeroCuenta;

    @BeforeEach
    void registrar() throws Exception {
        numeroCuenta = JsonPath.read(registrarCliente(DatosPrueba.registro()), "$.datos.cuenta.numeroCuenta");
    }

    @Test
    void ejecutivoAbonaYElClienteVeSaldoYMovimiento() throws Exception {
        String ejecutivo = iniciarSesionEjecutivo();

        mvc.perform(json(conToken(post("/cuentas/abonos"), ejecutivo),
                        new AbonoRequest(UUID.randomUUID().toString(), numeroCuenta, new BigDecimal("500.00"),
                                "Depósito en ventanilla")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.codigo").value(0))
                .andExpect(jsonPath("$.datos.tipo").value("ABONO"))
                .andExpect(jsonPath("$.datos.saldoResultante").value(500.0));

        String cliente = iniciarSesion(DatosPrueba.CORREO, DatosPrueba.PASSWORD);
        mvc.perform(conToken(cuerpo(post("/cuentas/consulta"), "{}"), cliente))
                .andExpect(jsonPath("$.datos.contenido[0].saldo").value(500.0));
        mvc.perform(conToken(cuerpo(post("/cuentas/movimientos/consulta"), "{\"tipo\": \"ABONO\"}"), cliente))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.datos.contenido.length()").value(1))
                .andExpect(jsonPath("$.datos.contenido[0].concepto").value("Depósito en ventanilla"))
                .andExpect(jsonPath("$.datos.contenido[0].numeroCuenta").value(numeroCuenta));
    }

    @Test
    void laMismaClaveRepetidaNoAbonaDosVeces() throws Exception {
        String ejecutivo = iniciarSesionEjecutivo();
        AbonoRequest abono = new AbonoRequest(UUID.randomUUID().toString(), numeroCuenta, new BigDecimal("250.00"),
                "Depósito en ventanilla");

        mvc.perform(json(conToken(post("/cuentas/abonos"), ejecutivo), abono)).andExpect(status().isCreated());
        mvc.perform(json(conToken(post("/cuentas/abonos"), ejecutivo), abono))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.datos.saldoResultante").value(250.0));
        mvc.perform(json(conToken(post("/cuentas/abonos"), ejecutivo), new AbonoRequest(abono.claveIdempotencia(),
                        numeroCuenta, new BigDecimal("300.00"), abono.concepto())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.tipo").value("CLAVE_IDEMPOTENCIA_REUTILIZADA"));

        mvc.perform(conToken(cuerpo(post("/cuentas/consulta"), "{\"numeroCuenta\": \"" + numeroCuenta + "\"}"), ejecutivo))
                .andExpect(jsonPath("$.datos.contenido[0].saldo").value(250.0));
    }

    @Test
    void clienteNoPuedeAbonar() throws Exception {
        String cliente = iniciarSesion(DatosPrueba.CORREO, DatosPrueba.PASSWORD);

        mvc.perform(json(conToken(post("/cuentas/abonos"), cliente),
                        new AbonoRequest(UUID.randomUUID().toString(), numeroCuenta, new BigDecimal("500.00"), "Depósito")))
                .andExpect(status().isForbidden());
    }

    @Test
    void otroClienteNoVeLosMovimientosAjenos() throws Exception {
        String ejecutivo = iniciarSesionEjecutivo();
        mvc.perform(json(conToken(post("/cuentas/abonos"), ejecutivo),
                        new AbonoRequest(UUID.randomUUID().toString(), numeroCuenta, new BigDecimal("500.00"), "Depósito")))
                .andExpect(status().isCreated());
        registrarCliente(DatosPrueba.registro("GOMA850220MJCMRN05", "GOMA850220XY2", "ana.gomez@correo.com",
                LocalDate.of(1985, 2, 20)));
        String otro = iniciarSesion("ana.gomez@correo.com", DatosPrueba.PASSWORD);

        mvc.perform(conToken(cuerpo(post("/cuentas/movimientos/consulta"), "{}"), otro))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.datos.contenido.length()").value(0));
        mvc.perform(conToken(cuerpo(post("/cuentas/movimientos/consulta"),
                        "{\"numeroCuenta\": \"" + numeroCuenta + "\"}"), otro))
                .andExpect(jsonPath("$.datos.contenido.length()").value(0));
    }

    @Test
    void baseRechazaAbonoSinEjecutivo() {
        Long cuentaId = jdbcTemplate.queryForObject("SELECT id FROM cuentas WHERE numero_cuenta = ?", Long.class,
                numeroCuenta);

        assertThatThrownBy(() -> jdbcTemplate.update("INSERT INTO movimientos_cuenta "
                        + "(cuenta_id, monto, saldo_resultante, tipo, concepto, clave_idempotencia) "
                        + "VALUES (?, 10.00, 10.00, 'ABONO', 'Depósito', 'clave-de-prueba-1')", cuentaId))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
