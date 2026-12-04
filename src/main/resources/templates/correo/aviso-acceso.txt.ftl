${producto}

Se inició sesión en tu cuenta de ${producto} (${destinatario}).

Cuándo: ${fecha}
Desde: ${plataforma}<#if dispositivo?has_content> (${dispositivo})</#if>
Verificación: ${metodo}
<#if plataformaAnterior?has_content>

Se cerró tu sesión anterior en ${plataformaAnterior}, porque solo puedes tener una sesión abierta a la vez.
</#if>

<#include "pie.txt.ftl">
