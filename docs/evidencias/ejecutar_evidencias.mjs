// Ejecuta la colección de Postman contra una instancia de la API y genera un reporte Markdown.
// Requiere Node 18 o superior (usa fetch). No modifica la colección.
//
//   node docs/evidencias/ejecutar_evidencias.mjs http://localhost:8081 docs/evidencias/EVIDENCIAS_LOCAL.md "PostgreSQL local"
//
// El token JWT se enmascara en el reporte.
import { readFileSync, writeFileSync } from 'node:fs';

const [, , baseUrl = 'http://localhost:8081', salida = 'docs/evidencias/EVIDENCIAS.md', entorno = 'local'] = process.argv;
const coleccion = JSON.parse(readFileSync(new URL('../postman/Onboarding.postman_collection.json', import.meta.url), 'utf8'));
const variables = { baseUrl, token: '', clienteId: '', numeroCuenta: '' };

const sustituir = (texto) => texto.replace(/\{\{(\w+)\}\}/g, (_, clave) => String(variables[clave] ?? ''));
const enmascarar = (texto) => texto.replace(/eyJ[\w-]+\.[\w-]+\.[\w-]+/g, 'eyJ…(token JWT enmascarado)…');
const esperado = (peticion) => Number(peticion.event[0].script.exec[0].match(/HTTP (\d{3})/)[1]);

const lineas = [];
let aprobadas = 0;
let total = 0;

for (const carpeta of coleccion.item) {
  lineas.push(`## ${carpeta.name}`, '');
  for (const peticion of carpeta.item) {
    total++;
    const { method, url, body, auth } = peticion.request;
    const ruta = sustituir(url.raw).replace(baseUrl, '');
    const headers = { Accept: 'application/json' };
    if (body) headers['Content-Type'] = 'application/json';
    if (auth?.type !== 'noauth' && variables.token) headers.Authorization = `Bearer ${variables.token}`;

    const cuerpo = body ? sustituir(body.raw) : undefined;
    const inicio = Date.now();
    const respuesta = await fetch(baseUrl + ruta, { method, headers, body: cuerpo });
    const milisegundos = Date.now() - inicio;
    const texto = await respuesta.text();
    let json = null;
    try { json = JSON.parse(texto); } catch { /* respuesta sin JSON */ }

    if (json?.cliente?.id && json?.cuenta?.numeroCuenta && !variables.clienteId) {
      variables.clienteId = json.cliente.id;
      variables.numeroCuenta = json.cuenta.numeroCuenta;
    }
    if (json?.token) variables.token = json.token;

    const codigo = esperado(peticion);
    const ok = respuesta.status === codigo;
    if (ok) aprobadas++;
    lineas.push(
      `### ${ok ? '✅' : '❌'} ${peticion.name}`, '',
      `\`${method} ${ruta}\` → **${respuesta.status}** (esperado ${codigo}) · ${milisegundos} ms`, '');
    if (cuerpo) lineas.push('<details><summary>Petición</summary>', '', '```json', cuerpo, '```', '', '</details>', '');
    const mostrado = json ? JSON.stringify(json, null, 2) : texto;
    lineas.push('```json', enmascarar(mostrado.length > 3000 ? mostrado.slice(0, 3000) + '\n…' : mostrado), '```', '');
  }
}

const salud = await fetch(baseUrl + '/actuator/health/liveness');
const cabeceras = ['content-security-policy', 'x-frame-options', 'x-content-type-options', 'referrer-policy', 'x-xss-protection']
  .map((h) => `| \`${h}\` | ${salud.headers.get(h) ?? '*(no se envía)*'} |`);

const reporte = [
  `# Evidencias de pruebas de la API: ${entorno}`, '',
  `- Fecha: ${new Date().toISOString()}`,
  `- URL: \`${baseUrl}\``,
  `- Resultado: **${aprobadas} de ${total}** peticiones con el código HTTP esperado`, '',
  'Generado con `node docs/evidencias/ejecutar_evidencias.mjs` a partir de `docs/postman/Onboarding.postman_collection.json`.', '',
  '## Cabeceras de seguridad', '', '| Cabecera | Valor |', '| --- | --- |', ...cabeceras, '',
  ...lineas
].join('\n');

writeFileSync(salida, reporte);
console.log(`${aprobadas}/${total} peticiones con el código esperado → ${salida}`);
process.exitCode = aprobadas === total ? 0 : 1;
