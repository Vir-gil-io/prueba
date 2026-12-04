# Servicios Proyecto

| Módulo | Documentación |
| --- | --- |
| Onboarding de clientes personas físicas (clientes, cuentas, usuarios, login JWT) | Documento técnico entregado por separado: diagrama entidad-relación, script de base de datos, despliegue en Render y evidencias de pruebas |
| Integración con GestoPago / PuntoRed (catálogo de productos) | Este archivo, a continuación |
| Pagos de servicios con GestoPago (`sendTx.do` / `confirmTx.do`) | Sección [Pagos de servicios](#pagos-de-servicios-con-gestopago) de este archivo; el análisis de riesgos y las evidencias se entregan por separado |

Swagger UI: `http://localhost:8081/swagger-ui.html`. Los endpoints de clientes, cuentas, usuarios y personas requieren
el JWT de `POST /auth/login` (botón **Authorize**).

## Roles y permisos

Cada usuario tiene un rol. Se valida por ruta en `SeguridadConfig` y por dueño del dato en los servicios.

| Operación | CLIENTE | EJECUTIVO |
| --- | --- | --- |
| `POST /clientes/consulta`, `/cuentas/consulta`, `/usuarios/consulta` | Solo sus propios datos | Todos |
| `PATCH /clientes` | Solo sus datos; no puede darse de baja ni reactivarse | Cualquier cliente, incluida la baja lógica |
| `POST /cuentas`, `PATCH /cuentas`, `PUT /usuarios/agregar`, `/personas` | 403 | Sí |
| `/pagos` | Sí, con sus cuentas | 403 |

- **Cuentas de CLIENTE:** el registro público (`POST /clientes`) siempre crea un usuario CLIENTE.
- **Primer EJECUTIVO:** se crea al arrancar si no existe ninguno, con `EJECUTIVO_INICIAL_CORREO` y `EJECUTIVO_INICIAL_PASSWORD`. La contraseña debe cumplir la política. Si ya existe un ejecutivo, esas variables no lo modifican.
- **Respuesta del login:** `POST /auth/login` devuelve `datos.usuario.rol` para que el front decida qué pantallas mostrar.
- **CORS:** un front web en otro dominio necesita su origen en `CORS_ORIGENES_PERMITIDOS`, separado por comas. Las apps móviles nativas no usan CORS.

## Convenciones de la API

- **Sin datos en la URL:** ningún endpoint usa `@PathVariable` ni `@RequestParam`. Todo llega en el cuerpo como DTO
  validado con `@Valid`; el identificador del recurso (`id`, `numeroCuenta`) también va en el cuerpo.
- **Una consulta por recurso:** `POST /clientes/consulta`, `/cuentas/consulta`, `/usuarios/consulta`,
  `/personas/consulta` y `/pagos/consulta` reciben criterios opcionales y combinables (`{}` = todos) con paginación (`pagina`, `tamanio`).
- **Respuesta uniforme:** éxito `{"codigo": 0, "mensaje": "...", "datos": ...}`; error `{"codigo": 1, "mensaje": "...",
  "tipo": "...", "errores": [{"campo", "mensaje"}], "ruta", "fecha"}`.
- **Errores centralizados:** `controller/ManejadorGlobalExcepciones` (`@RestControllerAdvice`) tiene un
  `@ExceptionHandler` por tipo de error; los controladores no validan ni usan `try-catch`.
- **Campos del servidor protegidos:** un campo que el DTO no declara (id, fechas, saldo...) se rechaza con
  400 `CAMPO_NO_PERMITIDO` (`spring.jackson.deserialization.fail-on-unknown-properties=true`).

---

# Integración con GestoPago / PuntoRed

Proyecto Java Spring Boot 3.3.6 (Java 17) al que se le agregó el consumo del servicio externo:

```
GET https://gestopago.portalventas.net/sistema/service/getProductList.do
```

El endpoint devuelve el catálogo de productos autorizado para el distribuidor en **XML** y requiere
`Authorization: Bearer <token>` y, opcionalmente, `X-API-Key`.

El catálogo se guarda en **MongoDB** y el endpoint propio lo lee desde esa caché. La API externa solo
se usa para sincronizar (o cuando la caché está vacía), de modo que las consultas normales no consumen
las 3 llamadas diarias que permite el proveedor.

## Solución implementada

Se respetó la estructura existente del proyecto (paquete `com.proyecto.servicios`):

| Capa | Clase / archivo | Responsabilidad |
| --- | --- | --- |
| Configuración | `config/GestoPagoProperties.java` | Propiedades `gestopago.auth.*` y `gestopago.service.*` enlazadas desde `application.properties`. |
| Configuración | `config/GestoPagoServiceClientConfiguration.java` | Configuración de los clientes Feign de servicios (catálogo y ventas): agrega el Bearer Token y la API Key **leyéndolos de configuración**, desactiva los reintentos automáticos y el log de Feign. No está anotada como `@Configuration` para no afectar a otros clientes. |
| Cliente | `client/GestoPagoProductFeignClient.java` | Cliente Feign con la URL base parametrizada y la ruta literal `/sistema/service/getProductList.do`, igual que el cliente de autenticación ya existente. |
| Cliente | `client/GestoPagoProductClient.java`, `client/GestoPagoExceptionMapper.java` | Aísla a Feign del resto de la app, valida que el token exista y traduce errores a excepciones de dominio. |
| Servicio | `service/GestoPagoProductService.java`, `service/Impl/GestoPagoProductServiceImpl.java` | Lee el catálogo desde MongoDB, sincroniza desde la API cuando se solicita o la caché está vacía y valida el código de negocio. |
| MongoDB | `entity/gestopago/CatalogoProducto.java`, `repositorys/catalogo/CatalogoProductoRepository.java`, `config/MongoConfig.java` | Documento, repositorio Spring Data MongoDB y configuración de escaneo del paquete Mongo. |
| Importación | `tools/CatalogoCsvImporter.java`, tarea `importCatalogo` | Importa el CSV del proveedor en MongoDB de forma idempotente (`upsert` por `_id`). |
| DTOs | `model/gestopago/ProductListResponse.java`, `MensajeResponse.java`, `ProductoResponse.java` | Modelos JAXB de la respuesta XML y contrato JSON del endpoint. |
| Mapper | `mapper/ProductListXmlMapper.java`, `mapper/CatalogoProductoMapper.java` | Convierten XML → DTO y documento Mongo ↔ DTO. |
| Controller | `controller/ProductoController.java` | `GET /productos/gestopago` devuelve el catálogo desde Mongo; `POST /productos/gestopago/sincronizar` fuerza la sincronización. Ambos responden con la estructura uniforme (`datos` = lista de productos). |
| Errores | `controller/ManejadorGlobalExcepciones.java` | Manejador global de toda la API: convierte cada tipo de fallo en un HTTP status y un `ErrorResponse` sin datos sensibles. |

## Configuración

Todas las propiedades están en `src/main/resources/application.properties` y admiten sobrescritura por
variables de entorno. **No hay tokens ni credenciales hardcodeados en el código fuente.**

| Propiedad | Variable de entorno | Descripción |
| --- | --- | --- |
| `gestopago.service.url` | `GESTOPAGO_SERVICE_URL` | URL base del servicio (por defecto `https://gestopago.portalventas.net`). |
| `gestopago.service.token` | `GESTOPAGO_SERVICE_TOKEN` | Token Bearer. Se acepta con o sin el prefijo `Bearer `. **Requerido** para invocar el endpoint. |
| `gestopago.service.api-key` | `GESTOPAGO_API_KEY` | Opcional; se envía como `X-API-Key` si se configura. |
| `gestopago.service.connect-timeout-ms` | `GESTOPAGO_CONNECT_TIMEOUT_MS` | Timeout de conexión de Feign (5000 ms por defecto). |
| `gestopago.service.read-timeout-ms` | `GESTOPAGO_READ_TIMEOUT_MS` | Timeout de lectura de Feign (10000 ms por defecto). |
| `gestopago.auth.*` | `GESTOPAGO_AUTH_*` | Credenciales del flujo de autenticación ya existente. |
| `spring.data.mongodb.uri` | `MONGODB_URI` | URI de MongoDB (por defecto `mongodb://127.0.0.1:27017/gestopago`). |
| `spring.data.mongodb.database` | `MONGODB_DATABASE` | Base de datos de la caché (por defecto `gestopago`). |

La colección utilizada es `catalogo_productos`.

Ejemplo:

```powershell
$env:GESTOPAGO_SERVICE_TOKEN = "<token de 24 horas obtenido de /jwt-gp/authenticate/>"
$env:GESTOPAGO_SERVICE_URL = "https://gestopago.portalventas.net"
$env:MONGODB_URI = "mongodb://127.0.0.1:27017/gestopago"
.\gradlew.bat bootRun
```

## Caché MongoDB e importación del CSV

Si la API está bloqueada o se quiere cargar el catálogo sin gastar llamadas, se puede importar el CSV
exportado por el proveedor. La tarea `importCatalogo` usa el driver oficial de MongoDB, interpreta
correctamente las comas y comillas del campo `legend`, y hace `upsert` por `_id`, por lo que se puede
ejecutar varias veces sin duplicar registros.

```powershell
.\gradlew.bat importCatalogo "-Pcsv=C:\ruta\gestopago.catalogo_productos.csv"
```

Parámetros opcionales:

```powershell
.\gradlew.bat importCatalogo `
  "-Pcsv=C:\ruta\gestopago.catalogo_productos.csv" `
  "-PmongoUri=mongodb://127.0.0.1:27017" `
  "-PmongoDatabase=gestopago" `
  "-PmongoCollection=catalogo_productos"
```

También se aceptan las variables de entorno `MONGODB_URI`, `MONGODB_DATABASE` y
`MONGODB_COLLECTION`, y `CATALOGO_CSV` para la ruta del archivo.

Flujo de lectura:

1. `GET /productos/gestopago` consulta `gestopago.catalogo_productos`.
2. Si la colección tiene documentos, responde desde Mongo **sin llamar a la API**.
3. Si está vacía, intenta una sincronización desde `getProductList.do`, guarda el resultado y lo devuelve.
4. `POST /productos/gestopago/sincronizar` fuerza una actualización desde la API y hace `upsert` en Mongo.

Para desarrollo local se configuró H2 en memoria por defecto, de modo que la aplicación arranca sin base
de datos externa. En producción se debe sobrescribir `SPRING_DATASOURCE_URL`,
`SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD` y
`SPRING_JPA_DATABASE_PLATFORM=org.hibernate.dialect.PostgreSQLDialect`.

## Manejo de errores

| Situación | Excepción | Respuesta HTTP |
| --- | --- | --- |
| Token no configurado, 401 o 403 del proveedor | `GestoPagoAuthenticationException` | 502 (el fallo es del servicio externo, no del cliente de la API) |
| Timeout de conexión/lectura | `GestoPagoTimeoutException` | 504 |
| Error de red o 5xx | `GestoPagoCommunicationException` | 502 |
| 4xx distinto a autenticación, XML inválido o código de negocio != `01` | `GestoPagoResponseException` | 502 |
| MongoDB no disponible | `CatalogoCacheException` | 503 |

Cuando el proveedor devuelve un código de negocio distinto de `01`, el cuerpo del error incluye lo que
reportó GestoPago (sin XML ni credenciales):

```json
{
  "codigo": 1,
  "mensaje": "El servicio externo devolvió una respuesta no válida",
  "tipo": "GESTOPAGO_RESPUESTA_INVALIDA",
  "ruta": "/productos/gestopago/sincronizar",
  "fecha": "2026-12-01T10:15:30-06:00",
  "codigoProveedor": "05",
  "mensajeProveedor": "Origen Valido"
}
```

Los logs registran el inicio y el fin de la invocación, la duración y la cantidad de productos.
En los errores se registra el tipo de excepción y el código HTTP/código de negocio; **nunca el token,
la API Key ni el XML crudo**.

## Pruebas

```powershell
.\gradlew.bat test
```

Incluye pruebas unitarias de la capa de servicio con Mockito (lectura desde caché, caché vacía con
sincronización, guardado en Mongo, catálogo vacío, código de negocio no exitoso, autenticación, timeout,
comunicación, respuesta HTTP no exitosa, error inesperado y fallo de MongoDB), pruebas del mapper XML y
pruebas del mapper documento ↔ DTO.

## Decisiones técnicas

1. **Feign** porque el proyecto ya lo usa para `GestoPagoAuthClient`; se mantiene la misma convención de
   URL base en propiedades y ruta en la anotación.
2. **XML crudo + JAXB** en lugar de un decoder automático: `spring-boot-starter-web` no incluye soporte
   XML por defecto y el proveedor devuelve atributos y `CDATA`; JAXB ya está disponible en el proyecto.
3. **Interceptor por cliente** para inyectar el token: evita pasar credenciales por parámetros de método,
   evita duplicación y garantiza que el valor siempre venga de configuración.
4. **Excepciones de dominio** en la capa de integración: el servicio y el controller no conocen Feign,
   lo que facilita las pruebas unitarias y mantiene el código desacoplado.
5. Se configuró **Java toolchain 17** en `build.gradle` y se actualizó Lombok a `1.18.48`. Así el proyecto
   compila igual desde terminal o desde un IDE que esté ejecutando Gradle con JDK 21/25 (Lombok 1.18.26
   fallaba con `NoSuchFieldException: TypeTag.UNKNOWN`).
6. El proveedor limita `getProductList.do` a **3 llamadas por día**; por eso `GET /productos/gestopago`
   lee siempre de MongoDB y la API queda solo como mecanismo de sincronización.
7. Se usó **Spring Data MongoDB** con un repositorio en un paquete separado (`repositorys/catalogo`)
   para que `@EnableJpaRepositories` no intente escanearlo como repositorio relacional.
8. La importación del CSV es idempotente y guarda los precios como `Decimal128` para conservar la
   precisión monetaria; al leerlos, Spring Data los convierte a `BigDecimal`.

---

# Pagos de servicios con GestoPago

`POST /pagos` paga un servicio (tipoFront 2) o una recarga / producto canjeable (tipoFront 1) con cargo a una
cuenta del cliente autenticado y envía la venta a `sendTx.do`. `POST /pagos/consulta` consulta los pagos propios
y `POST /pagos/verificacion` concilia de inmediato un pago sin resultado.

## Flujo

1. **Idempotencia:** el cliente envía `claveIdempotencia` (un UUID). La misma clave con los mismos datos devuelve
   el pago original (200) sin cobrar de nuevo; con otros datos responde 409.
2. **Disponibilidad:** sin token o sin llave/vector de cifrado responde 503 antes de cobrar.
3. **Validación contra el catálogo (MongoDB):** el producto debe existir y ser de un tipo pagable; en recargas el
   monto debe ser igual al precio; en servicios la comisión es el precio del catálogo. El servidor calcula comisión
   y total: el cliente no puede enviarlos (400 `CAMPO_NO_PERMITIDO`).
4. **Cargo** en una transacción corta con la cuenta bloqueada (`SELECT ... FOR UPDATE`): titular, cliente activo,
   cuenta ACTIVA, pago duplicado reciente, límite diario y saldo. El pago queda `PENDIENTE` con el total descontado.
5. **Envío** a `sendTx.do` fuera de la transacción, cifrado con AES-256-CBC, **sin reintentos**.
6. **Resultado** (con la fila del pago bloqueada): `APLICADO` (201); `RECHAZADO` con reintegro (422
   `PAGO_RECHAZADO` o 502 `PAGO_NO_PROCESADO`); o `EN_VERIFICACION` (202) cuando no hay certeza.
7. **Conciliación:** una tarea programada consulta `confirmTx.do` con los mismos parámetros, no antes de 62 s
   después del envío y nunca después de 24 h. Si vence ese plazo sin resultado, el pago pasa a
   `CONCILIACION_MANUAL` y el saldo sigue retenido.

Un timeout **nunca** se interpreta como "no procesado": solo se reintegra cuando la conexión no se pudo abrir, el
proveedor respondió HTTP 4xx o su código indica que la venta no se aplicó.

| Capa | Clases |
| --- | --- |
| Controller | `controller/PagoServicioController` |
| Servicios | `service/Impl/PagoServicioServiceImpl`, `service/Impl/ConciliacionPagoServiceImpl`, `service/pagos/*` (validador, registro del cargo, intérprete de códigos, procesador del resultado, tarea programada) |
| Integración | `client/GestoPagoTransaccionFeignClient`, `client/GestoPagoTransaccionClient`, `client/CifradorGestoPago` |
| Persistencia | `entity/pagos/*`, `repositorys/pagos/*`, migraciones `V5__pagos_servicio.sql` y `db/vendor/*/V6__indices_parciales_pagos.sql` |

## Configuración

| Propiedad | Variable de entorno | Descripción |
| --- | --- | --- |
| `gestopago.transaccion.clave-cifrado` | `GESTOPAGO_CLAVE_CIFRADO` | Llave AES-256 en Base64 (32 bytes) entregada por el proveedor. **Requerida.** |
| `gestopago.transaccion.vector-cifrado` | `GESTOPAGO_VECTOR_CIFRADO` | Vector de inicialización en Base64 (16 bytes). **Requerido.** |
| `gestopago.transaccion.unidad` | `GESTOPAGO_UNIDAD` | Unidad comercial reportada al proveedor (por defecto `ONBOARDING`). |
| Timeouts de Feign `gestoPagoTransaccion` | `GESTOPAGO_TX_CONNECT_TIMEOUT_MS`, `GESTOPAGO_TX_READ_TIMEOUT_MS` | 5000 ms y 65000 ms (el proveedor puede tardar hasta 62 s). |
| `pagos.monto-maximo` / `pagos.limite-diario` | `PAGOS_MONTO_MAXIMO`, `PAGOS_LIMITE_DIARIO` | 10000.00 por operación y 20000.00 por cuenta y día. |
| `pagos.conciliacion.*` | `PAGOS_CONCILIACION_HABILITADA`, `PAGOS_CONCILIACION_INTERVALO_MS` | Tarea de conciliación (activa, cada 60 s). |

El token Bearer es el mismo `GESTOPAGO_SERVICE_TOKEN` del catálogo. Ningún secreto se escribe en el código, en los
logs ni en las respuestas; la bitácora `bitacora_gestopago` guarda la solicitud sin credenciales y la respuesta con el
PIN enmascarado, como exige el proveedor.
