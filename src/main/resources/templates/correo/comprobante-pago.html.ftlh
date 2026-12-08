<#include "encabezado.html.ftlh">
<p style="margin:0 0 16px 0;font-size:16px;line-height:24px;">Tu pago de ${servicio} quedó aplicado.</p>
<table role="presentation" cellpadding="0" cellspacing="0" style="margin:0 0 16px 0;font-size:14px;line-height:22px;">
<tr><td style="padding:2px 16px 2px 0;color:#4B6B62;">Fecha</td><td style="padding:2px 0;">${fecha}</td></tr>
<tr><td style="padding:2px 16px 2px 0;color:#4B6B62;">Servicio</td><td style="padding:2px 0;">${servicio}</td></tr>
<tr><td style="padding:2px 16px 2px 0;color:#4B6B62;">Producto</td><td style="padding:2px 0;">${productoPagado}</td></tr>
<tr><td style="padding:2px 16px 2px 0;color:#4B6B62;">${etiquetaReferencia}</td><td style="padding:2px 0;">${referencia}</td></tr>
<tr><td style="padding:2px 16px 2px 0;color:#4B6B62;">Monto</td><td style="padding:2px 0;">${monto}</td></tr>
<tr><td style="padding:2px 16px 2px 0;color:#4B6B62;">Comisión</td><td style="padding:2px 0;">${comision}</td></tr>
<tr><td style="padding:2px 16px 2px 0;color:#4B6B62;font-weight:bold;">Total</td><td style="padding:2px 0;font-weight:bold;">${total}</td></tr>
<tr><td style="padding:2px 16px 2px 0;color:#4B6B62;">Cuenta</td><td style="padding:2px 0;">${cuenta}</td></tr>
<tr><td style="padding:2px 16px 2px 0;color:#4B6B62;">Autorización</td><td style="padding:2px 0;">${autorizacion}</td></tr>
<tr><td style="padding:2px 16px 2px 0;color:#4B6B62;">Folio</td><td style="padding:2px 0;">${folio}</td></tr>
</table>
<#if conCodigo>
<p style="margin:0 0 16px 0;font-size:14px;line-height:22px;">Consulta tu código en ${producto} &gt; Historial. Por seguridad no lo enviamos por correo.</p>
</#if>
<p style="margin:0 0 16px 0;font-size:14px;line-height:22px;"><a href="${urlHistorial}" style="color:#0D3B32;">Ver mi historial</a></p>
<#include "pie.html.ftlh">
