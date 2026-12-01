# Documento técnico: Onboarding de clientes personas físicas

Rama: `feature/IntegracionClientes` · Spring Boot 3.3.6 · Java 17 · PostgreSQL (H2 en pruebas) · Spring Security + JWT

## 1. Solución implementada

El sistema permite que un ejecutivo registre a un cliente persona física. **En una sola transacción**:

1. Se validan los datos (Bean Validation) y las reglas de negocio (unicidad de CURP, RFC y correo; política de contraseña).
2. Se guardan el cliente y su domicilio.
3. Se abre automáticamente una cuenta bancaria `ACTIVA` con un número único de 10 dígitos y el saldo inicial que
   define el sistema (`onboarding.saldo-inicial`, no negativo, validado al arrancar).
4. Se crea su usuario de acceso: el correo es el nombre de usuario y la contraseña se guarda con hash **BCrypt**.

Si falla cualquier paso no queda nada a medias. Después, el cliente inicia sesión en `POST /auth/login`, recibe
un **JWT** y con él consume los endpoints protegidos.

## 2. Arquitectura

Se respetó la estructura por capas que ya tenía el proyecto (`com.proyecto.servicios`):

| Capa | Paquete | Clases principales |
| --- | --- | --- |
| Controller | `controller` | `ClienteController`, `CuentaController`, `UsuarioController`, `AuthController`, `OnboardingExceptionHandler` |
| Service | `service`, `service/Impl` | `ClienteService`, `CuentaService`, `UsuarioService`, `AuthService`, `GeneradorNumeroCuenta` |
| Excepciones | `service/exception` | Jerarquía `OnboardingException` (sección 7) |
| Repositorio (JPA) | `repositorys/onboarding` | `ClienteRepository`, `CuentaRepository`, `UsuarioRepository`, `OnboardingSpecifications` |
| Entidades | `entity/onboarding`, `enums` | `Cliente`, `Domicilio`, `Cuenta`, `Usuario`; `Sexo`, `EstadoCivil`, `EstatusCuenta` |
| DTOs | `model/onboarding`, `model` | Records de petición y respuesta, `PaginaResponse`, `ErrorResponse` |
| Validación | `validacion` | `@Curp`, `@Rfc`, `@NombrePersona`, `@Telefono`, `@CodigoPostal`, `@CorreoElectronico`, `@MayorDeEdad`, `@TextoValido`, `@NombreLugar`, `PoliticaContrasena` |
| Mapper | `mapper` | `ClienteMapper`, `CuentaMapper`, `UsuarioMapper` |
| Seguridad | `security`, `config` | `JwtService`, `JwtAuthenticationFilter`, `ControlIntentosLogin`, `ManejadorErroresSeguridad`, `SeguridadConfig` |
| Configuración | `config` | `OnboardingProperties`, `SeguridadProperties`, `OnboardingConfig`, `FlywayConfig`, `ConfigDB`, `OpenApi` |

Los controladores solo traducen HTTP. La lógica y las transacciones viven en los servicios (`@Transactional`;
`readOnly` en las consultas), que devuelven DTOs y nunca entidades. Todas las dependencias se inyectan por constructor.

## 3. Base de datos

- Diagrama entidad-relación e índices: [`bd/diagrama_entidad_relacion.md`](bd/diagrama_entidad_relacion.md).
- Script de creación: [`bd/script_creacion_bd.sql`](bd/script_creacion_bd.sql), generado de las migraciones Flyway.

Las tablas se crean con **Flyway** (`V2__onboarding_clientes.sql`) al arrancar. Hibernate no genera esquema
(`hbm2ddl.auto=none`).

Decisiones de tipos de datos y uso de memoria:

| Decisión | Motivo |
| --- | --- |
| `INTEGER` (4 B) en `clientes`/`usuarios`, `BIGINT` (8 B) en `cuentas` | Un cliente puede tener varias cuentas, y 2 147 millones de clientes sobran. Cada FK hereda el tamaño de su PK. |
| `domicilios` comparte la PK con `clientes` | La relación 1:1 queda garantizada por la base, sin columna `id` ni índice extra. |
| `VARCHAR(n)` con el máximo de la regla de negocio | En PostgreSQL ocupa lo mismo que `TEXT`, pero documenta y limita el dato. |
| `VARCHAR` en lugar de `CHAR(n)` en CURP, RFC, teléfono y CP | Comparar un `CHAR` con un parámetro `VARCHAR` (así envía JDBC) impide usar el índice. Ese riesgo no compensa ninguna ventaja. |
| `CHAR(1)` solo en `sexo` | Valor de longitud fija que nunca se busca. |
| `NUMERIC(12,2)` ingreso y `NUMERIC(15,2)` saldo | Dinero exacto; nunca `FLOAT`. |
| `TIMESTAMP WITH TIME ZONE` | Fechas de auditoría sin ambigüedad de zona horaria. |
| Orden de columnas: ancho fijo primero, luego las variables | Reduce el relleno por alineación que PostgreSQL agrega en cada fila. |
| Índices parciales (`WHERE activo`, `WHERE estatus = 'ACTIVA'`) | Indexan solo las filas que se consultan: menos memoria y menos escritura. |
| `CHECK` en la base para las reglas por fila | CURP/RFC (regex), teléfono, CP, correo en minúsculas, ingreso > 0, saldo ≥ 0, catálogos, coherencia de la baja. Funciona como segunda línea de defensa. |
| `version` (bloqueo optimista) en `clientes` y `cuentas` | Dos actualizaciones simultáneas no se sobrescriben: la segunda recibe 409. |

**Portabilidad:** el SQL de V2 funciona igual en PostgreSQL 15+ y en H2 (usa `REGEXP_LIKE`), así que las pruebas
de integración ejecutan exactamente las mismas migraciones que producción. Lo exclusivo de PostgreSQL (índices
parciales) vive en `db/vendor/postgresql`. `FlywayConfig` detecta el motor y agrega su carpeta.

## 4. Reglas de negocio: dónde se cumplen

| Regla | Implementación |
| --- | --- |
| Mayor de edad (18+) | `@MayorDeEdad` en `fechaNacimiento` (registro y PATCH) |
| CURP, RFC y correo únicos | `ClienteServiceImpl.validarUnicidad` (mensaje específico) + restricciones `UNIQUE` (concurrencia) |
| Teléfono de 10 dígitos | `@Telefono` + `CHECK` en la base |
| Saldo inicial no negativo | `OnboardingProperties` (`@PositiveOrZero`, la app no arranca con un negativo), `CrearCuentaRequest`, `CuentaServiceImpl` y `CHECK (saldo >= 0)` |
| Número de cuenta único | `GeneradorNumeroCuenta` (aleatorio con `SecureRandom` + dígito Luhn, verifica existencia) + `UNIQUE` |
| Solo clientes activos con cuentas activas | `CuentaServiceImpl.abrirCuenta`/`actualizar` rechazan (422) y la baja pasa las cuentas `ACTIVA` a `INACTIVA` |
| CURP, RFC y número de cuenta inmutables | `@Null` en los DTOs de PATCH (400) y `updatable = false` en la entidad |
| Baja lógica | `PATCH /clientes/{id}` con `{"activo": false}`: cliente inactivo con `fecha_baja`, cuentas activas a `INACTIVA` y usuario inactivo |
| Un usuario por cliente | `UsuarioServiceImpl` (409) + `UNIQUE (cliente_id)` |
| Usuario creado activo, correo = usuario | `UsuarioServiceImpl.crearParaCliente` |
| Contraseña segura (8+, mayúscula, minúscula, número, especial) | `PoliticaContrasena` (devuelve todas las reglas incumplidas; además rechaza espacios y más de 72 bytes, porque BCrypt truncaría) |
| Contraseña cifrada | `BCryptPasswordEncoder`; el hash nunca sale en respuestas ni logs |
| Solo usuarios autenticados en endpoints protegidos | `SeguridadConfig` (denegar por defecto) + `JwtAuthenticationFilter` |
| Baja del cliente inactiva al usuario | `UsuarioServiceImpl.sincronizarConCliente`; el filtro JWT revisa `activo` en cada petición, así que un token emitido antes de la baja deja de servir de inmediato |

Reglas adicionales, propias de un sistema bancario:
- Una cuenta `CANCELADA` es definitiva.
- Solo se cancela una cuenta con saldo cero.
- Un cliente dado de baja no se modifica hasta que se reactiva (`{"activo": true}`). Las cuentas no se
  reactivan solas.

## 5. Validaciones obligatorias

| Campo | Regla | Mensaje |
| --- | --- | --- |
| Nombre, apellidos (y segundo nombre si se envía) | Obligatorios, solo letras (con acentos y Ñ) y espacios, 2–50 | `solo puede contener letras y espacios` / `debe tener entre 2 y 50 caracteres` |
| CURP | Obligatoria, 18 caracteres, regex oficial de RENAPO (fecha, sexo, entidad o `NE`, consonantes) | `debe contener exactamente 18 caracteres` / `no tiene un formato de CURP válido` |
| RFC | Obligatorio, 12 o 13 caracteres, regex (3–4 letras, fecha, homoclave) | `debe contener 12 o 13 caracteres` / `no tiene un formato de RFC válido` |
| Correo | Obligatorio, formato válido con dominio, máximo 100 | `no tiene un formato de correo válido` / `no debe exceder 100 caracteres` |
| Fecha de nacimiento | No futura, 18 años o más (y como máximo 120) | `no puede ser una fecha futura` / `el cliente debe ser mayor de edad (18 años o más)` |
| Código postal | Exactamente 5 dígitos | `debe contener exactamente 5 dígitos` |
| Ingreso mensual | Mayor a cero, máximo 2 decimales | `debe ser mayor a cero` |
| Teléfonos | Exactamente 10 dígitos | `debe contener exactamente 10 dígitos` |
| Textos libres (calle, colonia, empresa…) | Longitud máxima; rechaza `< > { }` y caracteres de control | `contiene caracteres no permitidos` |

Los datos se **normalizan** antes de guardarse (`NormalizadorTexto`):
- Nombres en mayúsculas, sin acentos, conservando la Ñ.
- CURP y RFC en mayúsculas.
- Correo en minúsculas.
- Espacios sobrantes eliminados.

Así, `José` y `jose` son el mismo nombre en las búsquedas, y `Juan@Correo.com` no puede registrarse dos veces.

Todas las respuestas de error usan el formato del proyecto (`GenericResponse`) más un tipo estable y el detalle por campo:

```json
{
  "codigo": 1,
  "mensaje": "La petición contiene datos inválidos",
  "tipo": "ERROR_VALIDACION",
  "errores": [{ "campo": "datosPersonales.curp", "mensaje": "no tiene un formato de CURP válido" }],
  "ruta": "/clientes",
  "fecha": "2026-12-01T10:15:30-06:00"
}
```

## 6. API REST

Métodos utilizados: **GET** (consultas), **POST** (altas) y **PATCH** (actualizaciones parciales y baja
lógica), más el `PUT /usuarios/agregar` que pide el enunciado. Las listas se paginan con `pagina` (desde 0) y
`tamanio` (1–100, por defecto 20). Documentación interactiva: `/swagger-ui.html`.

| Método | Ruta | Auth | Descripción | Respuestas |
| --- | --- | --- | --- | --- |
| POST | `/clientes` | Pública | Registrar cliente (+ cuenta + usuario) | 201, 400, 409 |
| GET | `/clientes` | JWT | Listar; filtros `nombre`, `apellidoPaterno`, `apellidoMaterno`, `activo`, `fechaDesde`, `fechaHasta` | 200, 400 |
| GET | `/clientes/{id}` | JWT | Cliente por id | 200, 404 |
| GET | `/clientes?curp=` · `?rfc=` · `?correo=` · `?numeroCuenta=` | JWT | Un cliente por clave única | 200, 400, 404 |
| PATCH | `/clientes/{id}` | JWT | Actualización parcial / baja lógica / reactivación | 200, 400, 404, 409, 422 |
| POST | `/cuentas` | JWT | Crear cuenta para un cliente activo | 201, 400, 404, 422 |
| GET | `/cuentas/{numeroCuenta}` | JWT | Cuenta por número | 200, 400, 404 |
| GET | `/cuentas/{numeroCuenta}/saldo` | JWT | Saldo de la cuenta | 200, 404 |
| GET | `/cuentas?clienteId=` · `?estatus=` | JWT | Cuentas de un cliente o por estatus (combinables) | 200, 400, 404 |
| PATCH | `/cuentas/{numeroCuenta}` | JWT | Cambiar estatus | 200, 400, 404, 422 |
| POST | `/auth/login` | Pública | Iniciar sesión (JWT) | 200, 401, 403, 429 |
| GET | `/usuarios/filtro` | JWT | Usuarios por `correo`, `activo`, `clienteId` | 200 |
| PUT | `/usuarios/agregar` | JWT | Crear el usuario de un cliente que no tiene | 201, 400, 404, 409, 422 |
| GET | `/productos/gestopago` | Pública | Catálogo GestoPago (entrega anterior, sin cambios) | 200 |

`POST /clientes` es público por diseño: el usuario de acceso nace con el registro, así que exigir un token para
registrarse haría imposible el primer acceso.

## 7. Consultas solicitadas

| Consulta | Implementación |
| --- | --- |
| Cliente por CURP | `ClienteRepository.findByCurp` → `GET /clientes?curp=` |
| Cliente por RFC | `ClienteRepository.findByRfc` → `GET /clientes?rfc=` |
| Cliente por correo | `ClienteRepository.findByCorreo` → `GET /clientes?correo=` |
| Cliente por número de cuenta | `ClienteRepository.buscarPorNumeroCuenta` (JPQL) → `GET /clientes?numeroCuenta=` |
| Clientes activos | `OnboardingSpecifications.clienteConEstado(true)` → `GET /clientes?activo=true` |
| Clientes en un rango de fechas | `registradoDesde` / `registradoAntesDe` → `GET /clientes?fechaDesde=&fechaHasta=` (días completos, zona `America/Mexico_City`) |
| Cuentas activas | `OnboardingSpecifications.cuentaConEstatus(ACTIVA)` → `GET /cuentas?estatus=ACTIVA` |
| Saldo de una cuenta | `CuentaRepository.consultarSaldo` (proyección JPQL, lee solo 3 columnas) → `GET /cuentas/{n}/saldo` |

Los filtros opcionales se combinan con **Specifications** de Spring Data, todos con parámetros enlazados (sin SQL
concatenado). Las consultas de clientes traen el domicilio en el mismo `SELECT` con `@EntityGraph` (sin N+1).

## 8. Excepciones personalizadas

| Excepción | HTTP | `tipo` |
| --- | --- | --- |
| `ClienteYaRegistradoException` (CURP y RFC del mismo cliente) | 409 | `CLIENTE_YA_REGISTRADO` |
| `CurpDuplicadaException` / `RfcDuplicadoException` (subclases de la anterior) | 409 | `CURP_DUPLICADA` / `RFC_DUPLICADO` |
| `CorreoDuplicadoException` | 409 | `CORREO_DUPLICADO` |
| `ClienteNoEncontradoException` / `CuentaNoEncontradaException` / `UsuarioNoEncontradoException` | 404 | `*_NO_ENCONTRADO/A` |
| `ValidacionException` (+ Bean Validation) | 400 | `ERROR_VALIDACION` |
| `ContrasenaInvalidaException` | 400 | `CONTRASENA_INVALIDA` |
| `CredencialesInvalidasException` | 401 | `CREDENCIALES_INVALIDAS` |
| `UsuarioInactivoException` | 403 | `USUARIO_INACTIVO` |
| `UsuarioYaRegistradoException` | 409 | `USUARIO_YA_REGISTRADO` |
| `ClienteInactivoException` / `OperacionNoPermitidaException` | 422 | `CLIENTE_INACTIVO` / `OPERACION_NO_PERMITIDA` |
| `DemasiadosIntentosException` | 429 (+ `Retry-After`) | `DEMASIADOS_INTENTOS` |

El manejador también traduce:
- JSON mal formado o enum inválido → 400 (indica los valores permitidos).
- Parámetros inválidos → 400.
- Choques de unicidad por concurrencia, detectados por el nombre de la restricción → 409.
- Bloqueo optimista → 409.
- Errores no previstos → 500, sin exponer detalles internos.

## 9. Seguridad

- **JWT HS256**:
  - Firmado con `JWT_SECRET` (mínimo 256 bits; la app no arranca con uno más corto).
  - Vigencia configurable (60 min por defecto).
  - Se verifican firma, emisor y expiración.
  - El token solo lleva ids y correo.
- **Revocación efectiva:** en cada petición el filtro comprueba que el usuario siga activo.
- **Login:**
  - Mismo mensaje y mismo tiempo de respuesta exista o no el correo (comparación BCrypt contra un hash ficticio), para no revelar qué correos están registrados.
  - Tras 5 fallos en 15 min, ese correo se bloquea 15 min (429).
- **Cabeceras:**
  - `Content-Security-Policy` restrictiva (protección vigente contra XSS).
  - `X-Frame-Options: DENY`, `X-Content-Type-Options: nosniff` y `Referrer-Policy: no-referrer`.
  - **No** se envía `X-XSS-Protection`, que es obsoleto.
- **Sin estado y sin CSRF:** la API no usa cookies de sesión. CORS cerrado salvo `CORS_ORIGENES_PERMITIDOS`.
- **Secretos solo por variables de entorno.** El `.env` local está en `.gitignore`. Los logs enmascaran correos y nunca registran contraseñas, hashes ni tokens.

## 10. Decisiones técnicas

1. **Gradle y no Maven:** el enunciado sugiere Maven, pero la primera entrega pide mantener los estándares del
   proyecto existente, que ya usa Gradle.
2. **Records como DTOs y mappers explícitos:** el proyecto ya tiene mappers manuales (`CatalogoProductoMapper`).
   Aquí hacen falta reglas de normalización por campo, que son más claras y fáciles de probar en código explícito.
3. **Validaciones como anotaciones reutilizables:** la misma regla sirve al registro y al PATCH, sin duplicarse.
4. **Búsqueda por nombre con coincidencia exacta normalizada:** usa los índices B-tree. Una búsqueda por
   "contiene" (`LIKE '%x%'`) recorrería la tabla completa.
5. **Número de cuenta con dígito verificador Luhn:** detecta errores de captura antes de consultar la base.
6. **`PATCH` con semántica explícita:** campo ausente o `null` no cambia nada, `""` borra un opcional, y los campos inmutables se rechazan.
7. **`jjwt` unificado en 0.12.6:** el proyecto mezclaba `jjwt-api` 0.12.6 con `impl` 0.11.5, una combinación que falla en tiempo de ejecución.
8. **Control de intentos en memoria:** suficiente para una instancia (Render Free). Con varias instancias se movería a Redis o a la base.

## 11. Pruebas y evidencias

```powershell
.\gradlew.bat test
```

- 117 pruebas nuevas, más las 17 que ya existían:
  - Unitarias de servicios con Mockito: alta, unicidad, baja lógica, reglas de cuentas, usuarios, login y bloqueo.
  - De validaciones con Bean Validation y fecha fija: CURP, RFC, teléfono, CP, correo, edad, contraseña.
  - De JWT y del generador de cuentas.
- 9 pruebas de integración de punta a punta (`OnboardingApiIntegrationTest`): contexto completo, migraciones
  reales en H2, seguridad, errores y cabeceras.
- Reporte HTML: `build/reports/tests/test/index.html`. Cobertura: `build/reports/jacoco/test/html/index.html`.
- Colección de Postman: [`postman/Onboarding.postman_collection.json`](postman/Onboarding.postman_collection.json)
  (34 peticiones, todas con la verificación del código HTTP esperado).

Evidencias de la API en ejecución (en [`evidencias/`](evidencias/)):

| Evidencia | Resultado |
| --- | --- |
| [`EVIDENCIAS_POSTGRESQL.md`](evidencias/EVIDENCIAS_POSTGRESQL.md): la colección completa contra PostgreSQL 18 | 34/34 con el código esperado |
| [`EVIDENCIAS_H2.md`](evidencias/EVIDENCIAS_H2.md): la misma colección contra el jar empaquetado con H2 | 34/34 |
| [`VERIFICACION_BD.txt`](evidencias/VERIFICACION_BD.txt): restricciones, índices, FKs sin índice, datos y planes de ejecución | 0 FK sin índice; los 4 `INSERT`/`UPDATE` inválidos rechazados por `CHECK`; `EXPLAIN` usa `uq_clientes_curp`, `ix_cuentas_activas` e `ix_clientes_activos` |
| 6 registros idénticos enviados **en paralelo** | 1 × 201 y 5 × 409 (`CLIENTE_YA_REGISTRADO`/`CURP_DUPLICADA`); ningún 500 |

Para regenerar las evidencias con la aplicación levantada:

```powershell
node docs/evidencias/ejecutar_evidencias.mjs http://localhost:8081 docs/evidencias/EVIDENCIAS_POSTGRESQL.md "PostgreSQL local"
```
```powershell
psql -d onboarding_clientes -f docs/evidencias/verificacion_bd.sql
```

## 12. Ejecución local

1. Crea `.env` en la raíz con `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`,
   `SPRING_DATASOURCE_DRIVER_CLASS_NAME=org.postgresql.Driver`,
   `SPRING_JPA_DATABASE_PLATFORM=org.hibernate.dialect.PostgreSQLDialect`, `MONGODB_URI` y, opcionalmente, `JWT_SECRET`.
2. Ejecuta `.\gradlew.bat bootRun`. La tarea carga el `.env` y Flyway crea las tablas.
3. Abre `http://localhost:8081/swagger-ui.html`.

Sin `.env`, la aplicación arranca con H2 en memoria. Despliegue: [`DESPLIEGUE_RENDER.md`](DESPLIEGUE_RENDER.md).
