${producto}

Tu pago de ${servicio} quedó aplicado.

Fecha: ${fecha}
Servicio: ${servicio}
Producto: ${productoPagado}
${etiquetaReferencia}: ${referencia}
Monto: ${monto}
Comisión: ${comision}
Total: ${total}
Cuenta: ${cuenta}
Autorización: ${autorizacion}
Folio: ${folio}
<#if conCodigo>

Consulta tu código en ${producto} > Historial. Por seguridad no lo enviamos por correo.
</#if>

Ver mi historial: ${urlHistorial}

<#include "pie.txt.ftl">
