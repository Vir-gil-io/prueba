<#include "encabezado.html.ftlh">
<p style="margin:0 0 16px 0;font-size:16px;line-height:24px;">Pediste restablecer la contraseña de ${destinatario}. Usa este código:</p>
<p style="margin:0 0 16px 0;font-family:Consolas,'Courier New',monospace;font-size:32px;letter-spacing:6px;font-weight:bold;color:#0D3B32;">${codigo}</p>
<p style="margin:0 0 16px 0;font-size:14px;line-height:22px;color:#4B6B62;">Vence en ${vigencia} y sirve una sola vez. No lo compartas con nadie: ${producto} nunca te lo pedirá por teléfono ni por mensaje.</p>
<p style="margin:0 0 16px 0;font-size:14px;line-height:22px;color:#4B6B62;">Si no lo pediste, ignora este correo: tu contraseña sigue igual.</p>
<#include "pie.html.ftlh">
