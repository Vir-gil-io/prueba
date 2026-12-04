package com.proyecto.servicios.enums;

/**
 * Las 32 entidades federativas con su clave INEGI y el código de dos letras que usa la CURP
 * (posiciones 12 y 13), en el orden de la clave.
 */
public enum EntidadFederativa {

    AGUASCALIENTES("01", "Aguascalientes", "AS"),
    BAJA_CALIFORNIA("02", "Baja California", "BC"),
    BAJA_CALIFORNIA_SUR("03", "Baja California Sur", "BS"),
    CAMPECHE("04", "Campeche", "CC"),
    COAHUILA("05", "Coahuila de Zaragoza", "CL"),
    COLIMA("06", "Colima", "CM"),
    CHIAPAS("07", "Chiapas", "CS"),
    CHIHUAHUA("08", "Chihuahua", "CH"),
    CIUDAD_DE_MEXICO("09", "Ciudad de México", "DF"),
    DURANGO("10", "Durango", "DG"),
    GUANAJUATO("11", "Guanajuato", "GT"),
    GUERRERO("12", "Guerrero", "GR"),
    HIDALGO("13", "Hidalgo", "HG"),
    JALISCO("14", "Jalisco", "JC"),
    MEXICO("15", "México", "MC"),
    MICHOACAN("16", "Michoacán de Ocampo", "MN"),
    MORELOS("17", "Morelos", "MS"),
    NAYARIT("18", "Nayarit", "NT"),
    NUEVO_LEON("19", "Nuevo León", "NL"),
    OAXACA("20", "Oaxaca", "OC"),
    PUEBLA("21", "Puebla", "PL"),
    QUERETARO("22", "Querétaro", "QT"),
    QUINTANA_ROO("23", "Quintana Roo", "QR"),
    SAN_LUIS_POTOSI("24", "San Luis Potosí", "SP"),
    SINALOA("25", "Sinaloa", "SL"),
    SONORA("26", "Sonora", "SR"),
    TABASCO("27", "Tabasco", "TC"),
    TAMAULIPAS("28", "Tamaulipas", "TS"),
    TLAXCALA("29", "Tlaxcala", "TL"),
    VERACRUZ("30", "Veracruz de Ignacio de la Llave", "VZ"),
    YUCATAN("31", "Yucatán", "YN"),
    ZACATECAS("32", "Zacatecas", "ZS");

    private final String clave;
    private final String nombre;
    private final String codigoCurp;

    EntidadFederativa(String clave, String nombre, String codigoCurp) {
        this.clave = clave;
        this.nombre = nombre;
        this.codigoCurp = codigoCurp;
    }

    /** Clave INEGI de dos dígitos, de "01" a "32". */
    public String clave() {
        return clave;
    }

    public String nombre() {
        return nombre;
    }

    public String codigoCurp() {
        return codigoCurp;
    }
}
