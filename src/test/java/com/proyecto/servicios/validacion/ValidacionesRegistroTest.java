package com.proyecto.servicios.validacion;

import com.proyecto.servicios.enums.EstadoCivil;
import com.proyecto.servicios.enums.Sexo;
import com.proyecto.servicios.model.onboarding.ActualizacionClienteRequest;
import com.proyecto.servicios.model.onboarding.ContactoDto;
import com.proyecto.servicios.model.onboarding.DatosPersonalesDto;
import com.proyecto.servicios.model.onboarding.DomicilioDto;
import com.proyecto.servicios.model.onboarding.InformacionLaboralDto;
import com.proyecto.servicios.model.onboarding.RegistroClienteRequest;
import com.proyecto.servicios.onboarding.DatosPrueba;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/** Reglas de validación obligatorias del registro, con la fecha "hoy" fijada en 2026-12-01. */
class ValidacionesRegistroTest {

    private static final Clock HOY = Clock.fixed(Instant.parse("2026-12-01T12:00:00Z"), ZoneOffset.UTC);
    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void crearValidador() {
        factory = Validation.byDefaultProvider().configure().clockProvider(() -> HOY).buildValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void cerrar() {
        factory.close();
    }

    @Test
    void unRegistroCompletoYCorrectoNoTieneErrores() {
        assertThat(validator.validate(DatosPrueba.registro())).isEmpty();
    }

    @Test
    void camposObligatoriosVacios() {
        RegistroClienteRequest request = new RegistroClienteRequest(
                new DatosPersonalesDto(" ", null, null, "", null, null, null, null, null, null),
                new ContactoDto(null, null, null),
                new DomicilioDto(null, null, null, null, null, null, null, null),
                new InformacionLaboralDto(null, null, null),
                null);

        Map<String, String> errores = errores(validator.validate(request));

        assertThat(errores).containsKeys(
                "datosPersonales.nombre", "datosPersonales.apellidoPaterno", "datosPersonales.apellidoMaterno",
                "datosPersonales.fechaNacimiento", "datosPersonales.curp", "datosPersonales.rfc",
                "datosPersonales.sexo", "datosPersonales.nacionalidad", "datosPersonales.estadoCivil",
                "contacto.correo", "contacto.telefonoMovil",
                "domicilio.calle", "domicilio.numeroExterior", "domicilio.colonia", "domicilio.municipio",
                "domicilio.estado", "domicilio.codigoPostal", "domicilio.pais",
                "informacionLaboral.ocupacion", "informacionLaboral.empresa", "informacionLaboral.ingresoMensual",
                "password");
        assertThat(errores).doesNotContainKeys("datosPersonales.segundoNombre", "contacto.telefonoAlternativo",
                "domicilio.numeroInterior");
    }

    @ParameterizedTest
    @ValueSource(strings = {"J", "Juan2", "Juan_Carlos", "María-José", "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA"})
    void nombreSoloLetrasYEspaciosEntre2Y50(String nombre) {
        assertThat(erroresDe(personales(nombre, LocalDate.of(1990, 5, 15), DatosPrueba.CURP, DatosPrueba.RFC)))
                .containsKey("nombre");
    }

    @ParameterizedTest
    @ValueSource(strings = {"Jo", "José María", "Ñoño", "Müller"})
    void nombresValidosConAcentosYEnie(String nombre) {
        assertThat(erroresDe(personales(nombre, LocalDate.of(1990, 5, 15), DatosPrueba.CURP, DatosPrueba.RFC)))
                .doesNotContainKey("nombre");
    }

    @ParameterizedTest
    @ValueSource(strings = {"PELJ900515HDFRPN0", "PELJ900515HDFRPN099", "PELJ901315HDFRPN09", "PELJ900515ZDFRPN09",
            "PELJ900515HXXRPN09", "1ELJ900515HDFRPN09"})
    void curpInvalida(String curp) {
        assertThat(erroresDe(personales("Juan", LocalDate.of(1990, 5, 15), curp, DatosPrueba.RFC))).containsKey("curp");
    }

    /** Siguen fallando por su motivo original (mes 13 y entidad XX), no por el dígito verificador. */
    @ParameterizedTest
    @ValueSource(strings = {"PELJ901315HDFRPN09", "PELJ900515HXXRPN09"})
    void curpConMesOEntidadInvalidosFallaPorFormato(String curp) {
        assertThat(erroresDe(personales("Juan", LocalDate.of(1990, 5, 15), curp, DatosPrueba.RFC)))
                .containsEntry("curp", "no tiene un formato de CURP válido");
    }

    @Test
    void curpDeNacidoEnElExtranjeroYEnMinusculas() {
        assertThat(erroresDe(personales("Juan", LocalDate.of(1990, 5, 15), "pelj900515hnerpn03", DatosPrueba.RFC)))
                .doesNotContainKey("curp");
    }

    @ParameterizedTest
    @ValueSource(strings = {"PEL900515AB1", "PELJ900515AB1"})
    void rfcDe12o13Caracteres(String rfc) {
        assertThat(erroresDe(personales("Juan", LocalDate.of(1990, 5, 15), DatosPrueba.CURP, rfc))).doesNotContainKey("rfc");
    }

    @ParameterizedTest
    @ValueSource(strings = {"PELJ900515AB", "PELJ900515AB12", "PELJ901515AB1", "PE1J900515AB1"})
    void rfcInvalido(String rfc) {
        assertThat(erroresDe(personales("Juan", LocalDate.of(1990, 5, 15), DatosPrueba.CURP, rfc))).containsKey("rfc");
    }

    @Test
    void fechaDeNacimientoFutura() {
        assertThat(erroresDe(personales("Juan", LocalDate.of(2027, 1, 1), DatosPrueba.CURP, DatosPrueba.RFC)))
                .containsEntry("fechaNacimiento", "no puede ser una fecha futura");
    }

    @Test
    void menorDeEdadPorUnDia() {
        assertThat(erroresDe(personales("Juan", LocalDate.of(2008, 12, 2), DatosPrueba.CURP, DatosPrueba.RFC)))
                .containsEntry("fechaNacimiento", "el cliente debe ser mayor de edad (18 años o más)");
    }

    @Test
    void edadDeCientoVeintiunAniosEsInvalida() {
        assertThat(erroresDe(personales("Juan", LocalDate.of(1905, 11, 30), DatosPrueba.CURP, DatosPrueba.RFC)))
                .containsEntry("fechaNacimiento", "no puede ser de hace más de 120 años");
    }

    @Test
    void edadDeCientoVeinteAniosEsValida() {
        assertThat(erroresDe(personales("Juan", LocalDate.of(1906, 12, 1), DatosPrueba.CURP, DatosPrueba.RFC)))
                .doesNotContainKey("fechaNacimiento");
    }

    @Test
    void correoConParteLocalDeSesentaYCincoEsInvalido() {
        String sesentaYCuatro = "a".repeat(64) + "@correo.com";

        // @Email de Hibernate también lo rechaza con el mensaje genérico; este dice el motivo.
        assertThat(erroresDe(new ContactoDto("a" + sesentaYCuatro, "5512345678", null)))
                .hasEntrySatisfying("correo", mensaje ->
                        assertThat(mensaje).contains("la parte antes de @ no debe exceder 64 caracteres"));
        assertThat(erroresDe(new ContactoDto(sesentaYCuatro, "5512345678", null))).doesNotContainKey("correo");
    }

    @Test
    void cumpleDieciochoHoy() {
        assertThat(erroresDe(personales("Juan", LocalDate.of(2008, 12, 1), DatosPrueba.CURP, DatosPrueba.RFC)))
                .doesNotContainKey("fechaNacimiento");
    }

    @ParameterizedTest
    @ValueSource(strings = {"551234567", "55123456789", "55-1234-567", "+525512345"})
    void telefonoDeExactamente10Digitos(String telefono) {
        assertThat(erroresDe(new ContactoDto(DatosPrueba.CORREO, telefono, telefono)))
                .containsKeys("telefonoMovil", "telefonoAlternativo");
    }

    @ParameterizedTest
    @ValueSource(strings = {"sin-arroba.com", "usuario@localhost", "a b@correo.com"})
    void correoConFormatoInvalido(String correo) {
        assertThat(erroresDe(new ContactoDto(correo, "5512345678", null))).containsKey("correo");
    }

    @Test
    void correoDeMasDe100Caracteres() {
        String correo = "a".repeat(60) + "@" + "d".repeat(40) + ".com";
        assertThat(correo).hasSize(105);
        assertThat(erroresDe(new ContactoDto(correo, "5512345678", null)))
                .containsEntry("correo", "no debe exceder 100 caracteres");
    }

    @ParameterizedTest
    @ValueSource(strings = {"0310", "031000", "0310A"})
    void codigoPostalDe5Digitos(String codigoPostal) {
        DomicilioDto domicilio = new DomicilioDto("Calle", "1", null, "Centro", "Municipio", "Estado", codigoPostal, "México");
        assertThat(erroresDe(domicilio)).containsKey("codigoPostal");
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-100.00", "100.123"})
    void ingresoMensualMayorACeroYConDosDecimales(String ingreso) {
        assertThat(erroresDe(new InformacionLaboralDto("Ocupación", "Empresa", new BigDecimal(ingreso))))
                .containsKey("ingresoMensual");
    }

    /** Nombres reales del catálogo de países (CLDR es-MX) con guion, apóstrofo tipográfico o paréntesis. */
    @ParameterizedTest
    @ValueSource(strings = {"Côte d’Ivoire", "Guinea-Bisáu", "Myanmar (Birmania)", "Timor-Leste", "O'Higgins"})
    void nacionalidadConGuionApostrofoOParentesisEsValida(String nacionalidad) {
        assertThat(erroresDe(personalesDeNacionalidad(nacionalidad))).doesNotContainKey("nacionalidad");
    }

    @ParameterizedTest
    @ValueSource(strings = {"Mexicana 2", "País 123"})
    void nacionalidadConDigitosEsInvalida(String nacionalidad) {
        assertThat(erroresDe(personalesDeNacionalidad(nacionalidad))).containsEntry("nacionalidad",
                "solo puede contener letras, espacios, puntos, guiones, apóstrofos y paréntesis");
    }

    @Test
    void textoLibreRechazaMarcado() {
        DomicilioDto domicilio = new DomicilioDto("<script>", "1", null, "Centro", "Municipio", "Estado", "03100", "México");
        assertThat(erroresDe(domicilio)).containsEntry("calle", "contiene caracteres no permitidos");
    }

    @Test
    void enLaActualizacionCurpYRfcNoSonModificables() {
        var datos = new ActualizacionClienteRequest.DatosPersonales(null, null, null, null, null, null, null, null,
                DatosPrueba.CURP, DatosPrueba.RFC);

        assertThat(erroresDe(datos))
                .containsEntry("curp", "no se puede modificar")
                .containsEntry("rfc", "no se puede modificar");
    }

    @Test
    void enLaActualizacionUnaCadenaVaciaBorraLosOpcionalesPeroNoLosObligatorios() {
        var datos = new ActualizacionClienteRequest.DatosPersonales("", "", null, null, null, null, null, null, null, null);
        var contacto = new ActualizacionClienteRequest.Contacto("", null, "");

        assertThat(erroresDe(datos)).containsKey("nombre").doesNotContainKey("segundoNombre");
        assertThat(erroresDe(contacto)).containsKey("correo").doesNotContainKey("telefonoAlternativo");
    }

    private static DatosPersonalesDto personales(String nombre, LocalDate fechaNacimiento, String curp, String rfc) {
        return new DatosPersonalesDto(nombre, null, "Pérez", "López", fechaNacimiento, curp, rfc,
                Sexo.H, "Mexicana", EstadoCivil.SOLTERO);
    }

    private static DatosPersonalesDto personalesDeNacionalidad(String nacionalidad) {
        return new DatosPersonalesDto("José", null, "Pérez", "López", LocalDate.of(1990, 5, 15), DatosPrueba.CURP,
                DatosPrueba.RFC, Sexo.H, nacionalidad, EstadoCivil.SOLTERO);
    }

    private static Map<String, String> erroresDe(Object objeto) {
        return errores(validator.validate(objeto));
    }

    private static <T> Map<String, String> errores(Set<ConstraintViolation<T>> violaciones) {
        return violaciones.stream().collect(Collectors.toMap(
                v -> v.getPropertyPath().toString(), ConstraintViolation::getMessage, (a, b) -> a + "; " + b));
    }
}
