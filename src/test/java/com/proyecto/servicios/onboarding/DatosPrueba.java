package com.proyecto.servicios.onboarding;

import com.proyecto.servicios.entity.onboarding.Cliente;
import com.proyecto.servicios.entity.onboarding.Cuenta;
import com.proyecto.servicios.entity.onboarding.Domicilio;
import com.proyecto.servicios.entity.onboarding.Usuario;
import com.proyecto.servicios.enums.EstadoCivil;
import com.proyecto.servicios.enums.EstatusCuenta;
import com.proyecto.servicios.enums.Sexo;
import com.proyecto.servicios.model.onboarding.ContactoDto;
import com.proyecto.servicios.model.onboarding.DatosPersonalesDto;
import com.proyecto.servicios.model.onboarding.DomicilioDto;
import com.proyecto.servicios.model.onboarding.InformacionLaboralDto;
import com.proyecto.servicios.model.onboarding.RegistroClienteRequest;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Datos válidos reutilizables en las pruebas; cada prueba cambia solo lo que necesita. */
public final class DatosPrueba {

    public static final String CURP = "PELJ900515HDFRPN07";
    public static final String RFC = "PELJ900515AB1";
    public static final String CORREO = "juan.perez@correo.com";
    public static final String PASSWORD = "Segura#2024";

    private DatosPrueba() {
    }

    public static RegistroClienteRequest registro() {
        return registro(CURP, RFC, CORREO, LocalDate.of(1990, 5, 15));
    }

    public static RegistroClienteRequest registro(String curp, String rfc, String correo, LocalDate fechaNacimiento) {
        return new RegistroClienteRequest(
                new DatosPersonalesDto("José", "Carlos", "Pérez", "López", fechaNacimiento, curp, rfc,
                        sexoDe(curp), "Mexicana", EstadoCivil.SOLTERO),
                new ContactoDto(correo, "5512345678", null),
                domicilio(),
                new InformacionLaboralDto("Ingeniero de software", "Tecnología Mexicana S.A. de C.V.", new BigDecimal("35000.00")),
                PASSWORD);
    }

    /** El sexo debe coincidir con la posición 11 de la CURP. */
    private static Sexo sexoDe(String curp) {
        return Sexo.valueOf(String.valueOf(curp.toUpperCase().charAt(10)));
    }

    public static DomicilioDto domicilio() {
        return new DomicilioDto("Av. Insurgentes Sur", "1234", "4B", "Del Valle", "Benito Juárez",
                "Ciudad de México", "03100", "México");
    }

    public static Cliente cliente(Integer id) {
        Cliente cliente = new Cliente();
        cliente.setId(id);
        cliente.setNombre("JOSE");
        cliente.setApellidoPaterno("PEREZ");
        cliente.setApellidoMaterno("LOPEZ");
        cliente.setFechaNacimiento(LocalDate.of(1990, 5, 15));
        cliente.setCurp(CURP);
        cliente.setRfc(RFC);
        cliente.setSexo(Sexo.H);
        cliente.setNacionalidad("MEXICANA");
        cliente.setEstadoCivil(EstadoCivil.SOLTERO);
        cliente.setCorreo(CORREO);
        cliente.setTelefonoMovil("5512345678");
        cliente.setOcupacion("Ingeniero");
        cliente.setEmpresa("Empresa");
        cliente.setIngresoMensual(new BigDecimal("35000.00"));
        Domicilio domicilio = new Domicilio();
        domicilio.setCalle("Calle");
        domicilio.setNumeroExterior("1");
        domicilio.setColonia("Centro");
        domicilio.setMunicipio("Municipio");
        domicilio.setEstado("Estado");
        domicilio.setCodigoPostal("01000");
        domicilio.setPais("México");
        cliente.asignarDomicilio(domicilio);
        return cliente;
    }

    public static Cuenta cuenta(Cliente cliente, EstatusCuenta estatus, String saldo) {
        Cuenta cuenta = new Cuenta();
        cuenta.setId(10L);
        cuenta.setCliente(cliente);
        cuenta.setNumeroCuenta("1234567897");
        cuenta.setSaldo(new BigDecimal(saldo));
        cuenta.setEstatus(estatus);
        return cuenta;
    }

    public static Usuario usuario(Cliente cliente, String hash) {
        Usuario usuario = new Usuario();
        usuario.setId(20);
        usuario.setCliente(cliente);
        usuario.setCorreo(cliente.getCorreo());
        usuario.setPassword(hash);
        usuario.setActivo(cliente.isActivo());
        return usuario;
    }
}
