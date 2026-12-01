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

1. Entra a <https://www.mongodb.com/cloud/atlas/register> y crea una cuenta, o inicia sesión.
2. **Create** → plan **M0 (Free)** → proveedor AWS, región `us-east-1` (cerca de Render Ohio) → **Create Deployment**.
3. En **Database Access** → **Add New Database User**:
   - Método: *Password*.
   - Usuario: `onboarding_app`.
   - Genera una contraseña con **Autogenerate Secure Password** y guárdala en tu gestor de contraseñas.
   - Rol: *Read and write to any database*.
4. En **Network Access** → **Add IP Address** → **Allow Access from Anywhere** (`0.0.0.0/0`).
   El plan Free de Render no tiene IP fija, así que no se puede restringir por IP. La protección la dan el
   usuario y la contraseña.
5. En **Database** → **Connect** → **Drivers** copia la cadena de conexión. Agrégale el nombre de la base
   `gestopago` antes del `?`:
   ```
   mongodb+srv://onboarding_app:<contraseña>@<tu-cluster>.mongodb.net/gestopago?retryWrites=true&w=majority
   ```
6. Importa el CSV del catálogo a Atlas desde tu PC. La variable evita que la contraseña quede en el historial
   de comandos:
   ```powershell
   $env:MONGODB_URI = "mongodb+srv://onboarding_app:<contraseña>@<tu-cluster>.mongodb.net/gestopago?retryWrites=true&w=majority"
   ```
   ```powershell
   .\gradlew.bat importCatalogo "-Pcsv=C:\Users\jifac\Downloads\gestopago.catalogo_productos.csv"
   ```
   ```powershell
   Remove-Item Env:MONGODB_URI
   ```
   En Atlas → **Browse Collections** debe aparecer `gestopago.catalogo_productos` con los mismos documentos
   que tienes en local (903).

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
3. Prueba el flujo completo desde PowerShell, cambiando la URL:

   ```powershell
   $api = "https://servicios-onboarding-xxxx.onrender.com"
   ```
   ```powershell
   $registro = @{
     datosPersonales    = @{ nombre = "Juan"; apellidoPaterno = "Pérez"; apellidoMaterno = "López"; fechaNacimiento = "1990-05-15"; curp = "PELJ900515HDFRPN09"; rfc = "PELJ900515AB1"; sexo = "H"; nacionalidad = "Mexicana"; estadoCivil = "SOLTERO" }
     contacto           = @{ correo = "juan.perez@correo.com"; telefonoMovil = "5512345678" }
     domicilio          = @{ calle = "Av. Insurgentes Sur"; numeroExterior = "1234"; colonia = "Del Valle"; municipio = "Benito Juárez"; estado = "Ciudad de México"; codigoPostal = "03100"; pais = "México" }
     informacionLaboral = @{ ocupacion = "Ingeniero"; empresa = "Tecnología Mexicana"; ingresoMensual = 35000 }
     password           = "Segura#2024"
   } | ConvertTo-Json -Depth 5
   Invoke-RestMethod -Method Post -Uri "$api/clientes" -ContentType "application/json; charset=utf-8" -Body ([Text.Encoding]::UTF8.GetBytes($registro))
   ```
   ```powershell
   $login = Invoke-RestMethod -Method Post -Uri "$api/auth/login" -ContentType "application/json" -Body '{"correo":"juan.perez@correo.com","password":"Segura#2024"}'
   ```
   ```powershell
   Invoke-RestMethod -Uri "$api/clientes?curp=PELJ900515HDFRPN09" -Headers @{ Authorization = "Bearer $($login.token)" }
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
