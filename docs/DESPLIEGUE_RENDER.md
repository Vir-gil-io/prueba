# Despliegue en Render, paso a paso

Se despliega con un **Blueprint** (`render.yaml` en la raíz del repositorio) que crea dos recursos de una vez:

| Recurso | Tipo | Plan | Para qué |
| --- | --- | --- | --- |
| `servicios-onboarding` | Web Service (Docker) | Free | La API Spring Boot |
| `onboarding-db` | Render Postgres 18 | Free | Clientes, domicilios, cuentas, usuarios y tokens de GestoPago |

Render no ofrece MongoDB, así que el catálogo de productos va en **MongoDB Atlas** (plan gratuito M0).

> **Límites del plan Free que debes conocer**
> - La Postgres gratuita **expira a los 30 días** de crearse (luego hay 14 días de gracia y se borra).
>   Crea el despliegue cerca de la fecha de entrega.
> - El web service se **duerme tras 15 minutos sin tráfico**. La primera petición después tarda
>   alrededor de 1 minuto en responder. Ábrelo un momento antes de presentarlo.
> - Cada cuenta tiene 750 horas gratis al mes de instancias Free.

---

## Paso 1. Subir el código a GitHub

Render lee el código y el `render.yaml` desde GitHub, en la rama `feature/IntegracionClientes`.

```powershell
git push -u origin feature/IntegracionClientes
```

Verifica en `https://github.com/Vir-gil-io/prueba/tree/feature/IntegracionClientes` que estén `render.yaml`,
`Dockerfile` y `docker/entrypoint.sh`. **Verifica también que `.env` NO aparezca**: está en `.gitignore`.

## Paso 2. MongoDB Atlas (catálogo de productos)

Los nombres de menú son los de la interfaz actual de Atlas (barra lateral → sección **Security**).

1. **Cuenta.** Regístrate en <https://www.mongodb.com/cloud/atlas/register> (con Google o con correo; si usas
   correo, confírmalo). Atlas te pide crear una organización y un proyecto: llama al proyecto `onboarding-clientes`.
2. **Cluster gratuito.** En **Clusters** → **Create** (o **Build a Cluster**):
   - Plan: **Free**. No elijas *Flex* ni *Dedicated*, que son de pago.
   - Proveedor **AWS**, región **us-east-2 (Ohio)** si aparece (es donde corre Render), si no **us-east-1 (N. Virginia)**.
   - Nombre: `onboarding`. Desmarca **Preload sample dataset**.
   - **Create Deployment**. Si aparece el asistente "Connect to onboarding", ciérralo: los pasos 3 y 4 lo hacen
     de forma explícita.
3. **Usuario de la base.** Barra lateral → **Security** → **Database & Network Access** → **Database Users** →
   **Add New Database User**:
   - Authentication Method: **Password**. Usuario: `onboarding_app`.
   - **Autogenerate Secure Password** → **Copy** y guárdala en tu gestor de contraseñas (la generada solo trae
     letras y números; si escribes una propia con `@ : / ? # %`, tendrás que codificarla en la URL).
   - Database User Privileges → **Specific Privileges** → **Add Specific Privilege** → rol **readWrite**,
     database **`gestopago`**, colección vacía. Mínimo privilegio: el usuario solo puede tocar esa base.
   - **Add User**.
4. **Acceso de red.** **Security** → **Database & Network Access** → **IP Access List** → **Add IP Address** →
   **Allow Access from Anywhere** (`0.0.0.0/0`), comentario `Render Free (sin IP fija)` → **Confirm**. Espera a que
   el estado pase de *Pending* a *Active* (1–2 minutos). Render Free no tiene IP fija, por eso no se puede restringir
   por IP; la protección la dan el usuario, la contraseña y TLS (obligatorio en Atlas).
5. **Cadena de conexión.** **Clusters** → **Connect** → **Drivers** → Driver **Java**, versión **5.x** o superior.
   Copia la cadena en tu gestor de contraseñas (**nunca** en un archivo del repositorio) y haz dos cambios:
   - Justo después de `mongodb+srv://` viene `onboarding_app:<db_password>@`: cambia `<db_password>` por la
     contraseña del paso 3.
   - Inserta `gestopago` justo después de `.mongodb.net/`. Sin credenciales, el resto de la cadena queda así:
   ```
   mongodb+srv://onboarding.xxxxx.mongodb.net/gestopago?retryWrites=true&w=majority&appName=onboarding
   ```
6. **Probar la conexión** con `mongosh` (pide la contraseña sin mostrarla ni guardarla en el historial):
   ```powershell
   mongosh "mongodb+srv://onboarding.xxxxx.mongodb.net/gestopago" --username onboarding_app
   ```
   Dentro de mongosh, `db.runCommand({ ping: 1 })` debe responder `{ ok: 1 }`. Sal con `exit`.
7. **Importar el CSV.** Desde la carpeta del proyecto. `Read-Host` pide la cadena sin dejarla en el historial
   de PowerShell:
   ```powershell
   $env:MONGODB_URI = Read-Host "Pega la cadena de Atlas"
   ```
   ```powershell
   .\gradlew.bat importCatalogo "-Pcsv=C:\Users\jifac\Downloads\gestopago.catalogo_productos.csv"
   ```
   ```powershell
   Remove-Item Env:MONGODB_URI
   ```
   La salida debe terminar con `MongoDB gestopago.catalogo_productos: 903 documentos en total` (lo mismo que tu
   Mongo local). La importación es idempotente: si la repites no duplica nada.
8. **Verificar.** **Clusters** → **Browse Collections** → `gestopago` → `catalogo_productos`: 903 documentos.
   Guarda la cadena del paso 5: es el valor de `MONGODB_URI` en Render.

## Paso 3. Crear la cuenta de Render y conectar GitHub

1. Entra a <https://dashboard.render.com/register>. Lo más simple es registrarte con **GitHub**.
2. Autoriza la aplicación de Render en GitHub con acceso al repositorio `Vir-gil-io/prueba`.

## Paso 4. Crear el Blueprint

1. En el Dashboard: **New +** → **Blueprint**.
2. Elige el repositorio `Vir-gil-io/prueba`.
3. **Branch:** `feature/IntegracionClientes`. **Blueprint Path:** `render.yaml`. Nombre del Blueprint: `onboarding-clientes`.
4. Render muestra el plan: 1 web service `servicios-onboarding` y 1 base `onboarding-db`, ambos *Free*.
5. Render pide los valores marcados como secretos (`sync: false`). Captúralos:

   | Variable | Valor |
   | --- | --- |
   | `MONGODB_URI` | La cadena de Atlas del paso 2.5 |
   | `GESTOPAGO_SERVICE_TOKEN` | Tu token Bearer de GestoPago |
   | `GESTOPAGO_ID_DISTRIBUIDOR` | Tu id de distribuidor (**solo número**) |
   | `GESTOPAGO_CODIGO_DISPOSITIVO` | Tu código de dispositivo |
   | `GESTOPAGO_PASSWORD` | Tu contraseña de GestoPago |

   No necesitas capturar estas, porque Render las llena solo:
   - `JWT_SECRET`: Render genera un valor aleatorio.
   - `DATABASE_URL`, `SPRING_DATASOURCE_USERNAME` y `SPRING_DATASOURCE_PASSWORD`: vienen de la base `onboarding-db`.
6. Pulsa **Apply**. Render crea la base y después construye la imagen Docker. La primera compilación tarda de
   5 a 10 minutos.

## Paso 5. Comprobar el despliegue

1. **Dashboard** → `servicios-onboarding` → **Logs**. Debes ver, en este orden:
   - `Ubicaciones de migración: [classpath:db/migration, classpath:db/vendor/postgresql]`
   - `Successfully applied 3 migrations` (V1, V2 y V3)
   - `Started App in ... seconds`
   - El estado del servicio cambia a **Live**.
2. Copia la URL pública (`https://servicios-onboarding-xxxx.onrender.com`) y comprueba en el navegador:
   - `https://<tu-url>/actuator/health/liveness` → `{"status":"UP"}`
   - `https://<tu-url>/swagger-ui.html` → documentación interactiva
   - `https://<tu-url>/productos/gestopago` → catálogo desde Atlas
3. Prueba el flujo completo desde PowerShell, cambiando la URL. La API queda pública en Internet, así que
   elige una contraseña propia para el cliente de prueba (mínimo 8 caracteres, con mayúscula, minúscula, número
   y carácter especial). `Read-Host` la pide sin dejarla en el historial ni en este repositorio:

   ```powershell
   $api = "https://servicios-onboarding-xxxx.onrender.com"
   ```
   ```powershell
   $clave = Read-Host "Contraseña para el cliente de prueba"
   ```
   ```powershell
   $registro = @{
     datosPersonales    = @{ nombre = "Juan"; apellidoPaterno = "Pérez"; apellidoMaterno = "López"; fechaNacimiento = "1990-05-15"; curp = "PELJ900515HDFRPN09"; rfc = "PELJ900515AB1"; sexo = "H"; nacionalidad = "Mexicana"; estadoCivil = "SOLTERO" }
     contacto           = @{ correo = "juan.perez@correo.com"; telefonoMovil = "5512345678" }
     domicilio          = @{ calle = "Av. Insurgentes Sur"; numeroExterior = "1234"; colonia = "Del Valle"; municipio = "Benito Juárez"; estado = "Ciudad de México"; codigoPostal = "03100"; pais = "México" }
     informacionLaboral = @{ ocupacion = "Ingeniero"; empresa = "Tecnología Mexicana"; ingresoMensual = 35000 }
     password           = $clave
   } | ConvertTo-Json -Depth 5
   Invoke-RestMethod -Method Post -Uri "$api/clientes" -ContentType "application/json; charset=utf-8" -Body ([Text.Encoding]::UTF8.GetBytes($registro))
   ```
   ```powershell
   $credenciales = @{ correo = "juan.perez@correo.com"; password = $clave } | ConvertTo-Json
   $login = Invoke-RestMethod -Method Post -Uri "$api/auth/login" -ContentType "application/json; charset=utf-8" -Body ([Text.Encoding]::UTF8.GetBytes($credenciales))
   ```
   ```powershell
   Invoke-RestMethod -Uri "$api/clientes?curp=PELJ900515HDFRPN09" -Headers @{ Authorization = "Bearer $($login.token)" }
   ```
   ```powershell
   Remove-Variable clave, credenciales, login
   ```

   También puedes importar `docs/postman/Onboarding.postman_collection.json` en Postman y cambiar la
   variable `baseUrl` por tu URL de Render.

## Paso 6. Actualizaciones

Cada `git push` a `feature/IntegracionClientes` redespliega automáticamente (`autoDeployTrigger: commit`).
Las migraciones nuevas (`V4__...sql`) se aplican solas al arrancar. **Nunca edites una migración ya aplicada**:
Flyway compara checksums y la aplicación no arrancaría.

## Solución de problemas

| Síntoma en los logs | Causa | Solución |
| --- | --- | --- |
| `Migration checksum mismatch` | Se editó una migración ya aplicada | Revertir el cambio y crear una migración nueva |
| `JWT_SECRET debe tener al menos 32 bytes` | Se reemplazó el secreto por uno corto | En **Environment**, borrar `JWT_SECRET` y volver a sincronizar el Blueprint para que se regenere |
| `Failed to convert ... GESTOPAGO_ID_DISTRIBUIDOR` | El id no es numérico | Corregir la variable en **Environment** |
| `Timed out after 30000 ms while waiting ... mongodb` en `/productos` | Atlas no accesible | Revisar `MONGODB_URI` y que Network Access tenga `0.0.0.0/0` |
| El servicio tarda ~1 min en responder | El plan Free se durmió | Es normal; la siguiente petición es inmediata |
| `Connection refused` a Postgres | La base aún no está lista o expiró (30 días) | Esperar a que `onboarding-db` esté *Available*; si expiró, actualizarla a un plan de pago o recrearla |

El estado de la base se ve en el Dashboard → `onboarding-db` → **Info** (fecha de expiración incluida).
