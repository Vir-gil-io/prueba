<#include "encabezado.html.ftlh">
<p style="margin:0 0 16px 0;font-size:16px;line-height:24px;">Se inició sesión en tu cuenta de ${producto} (${destinatario}).</p>
<table role="presentation" cellpadding="0" cellspacing="0" style="margin:0 0 16px 0;font-size:14px;line-height:22px;">
<tr><td style="padding:2px 16px 2px 0;color:#4B6B62;">Cuándo</td><td style="padding:2px 0;">${fecha}</td></tr>
<tr><td style="padding:2px 16px 2px 0;color:#4B6B62;">Desde</td><td style="padding:2px 0;">${plataforma}<#if dispositivo?has_content> (${dispositivo})</#if></td></tr>
<tr><td style="padding:2px 16px 2px 0;color:#4B6B62;">Verificación</td><td style="padding:2px 0;">${metodo}</td></tr>
</table>
<#if plataformaAnterior?has_content>
<p style="margin:0 0 16px 0;font-size:14px;line-height:22px;">Se cerró tu sesión anterior en ${plataformaAnterior}, porque solo puedes tener una sesión abierta a la vez.</p>
</#if>
<#include "pie.html.ftlh">
