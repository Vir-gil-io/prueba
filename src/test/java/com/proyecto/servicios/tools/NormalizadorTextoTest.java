package com.proyecto.servicios.tools;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class NormalizadorTextoTest {

    @Test
    void nombresEnMayusculasSinAcentosConservandoLaEnie() {
        assertThat(NormalizadorTexto.nombre("  josé   maría ")).isEqualTo("JOSE MARIA");
        assertThat(NormalizadorTexto.nombre("Peña Güémez")).isEqualTo("PEÑA GUEMEZ");
        assertThat(NormalizadorTexto.nombre("ñuño")).isEqualTo("ÑUÑO");
    }

    @Test
    void cadenaVaciaONulaSeConvierteEnNulo() {
        assertThat(NormalizadorTexto.nombre("   ")).isNull();
        assertThat(NormalizadorTexto.texto(null)).isNull();
    }

    @Test
    void correoEnMinusculasYClavesEnMayusculas() {
        assertThat(NormalizadorTexto.correo(" Juan.Perez@Correo.COM ")).isEqualTo("juan.perez@correo.com");
        assertThat(NormalizadorTexto.clave(" pelj900515ab1 ")).isEqualTo("PELJ900515AB1");
    }

    @Test
    void enmascararCorreoParaLogs() {
        assertThat(NormalizadorTexto.enmascararCorreo("juan.perez@correo.com")).isEqualTo("j***@correo.com");
        assertThat(NormalizadorTexto.enmascararCorreo("sin-arroba")).isEqualTo("***");
    }

    @Test
    void enmascararFinalDejaSoloLosUltimosCuatro() {
        assertThat(NormalizadorTexto.enmascararFinal("012345678901")).isEqualTo("•••• 8901");
        assertThat(NormalizadorTexto.enmascararFinal(" 5512345678 ")).isEqualTo("•••• 5678");
        assertThat(NormalizadorTexto.enmascararFinal("1234")).isEqualTo("••••");
        assertThat(NormalizadorTexto.enmascararFinal(null)).isNull();
    }
}
