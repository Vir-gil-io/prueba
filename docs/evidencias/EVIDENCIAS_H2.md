# Evidencias de pruebas de la API: H2 en memoria (jar empaquetado)

- Fecha: 2026-12-01T16:04:21.722Z
- URL: `http://localhost:8082`
- Resultado: **34 de 34** peticiones con el código HTTP esperado

Generado con `node docs/evidencias/ejecutar_evidencias.mjs` a partir de `docs/postman/Onboarding.postman_collection.json`.

## Cabeceras de seguridad

| Cabecera | Valor |
| --- | --- |
| `content-security-policy` | default-src 'self'; script-src 'self'; style-src 'self' 'unsafe-inline'; img-src 'self' data:; font-src 'self' data:; connect-src 'self'; object-src 'none'; base-uri 'self'; form-action 'self'; frame-ancestors 'none' |
| `x-frame-options` | DENY |
| `x-content-type-options` | nosniff |
| `referrer-policy` | no-referrer |
| `x-xss-protection` | *(no se envía)* |

## 1. Registro y login

### ✅ Registrar cliente

`POST /clientes` → **201** (esperado 201) · 1350 ms

<details><summary>Petición</summary>

```json
{
  "datosPersonales": {
    "nombre": "Juan",
    "segundoNombre": "Carlos",
    "apellidoPaterno": "Pérez",
    "apellidoMaterno": "López",
    "fechaNacimiento": "1990-05-15",
    "curp": "PELJ900515HDFRPN09",
    "rfc": "PELJ900515AB1",
    "sexo": "H",
    "nacionalidad": "Mexicana",
    "estadoCivil": "SOLTERO"
  },
  "contacto": {
    "correo": "juan.perez@correo.com",
    "telefonoMovil": "5512345678",
    "telefonoAlternativo": "5587654321"
  },
  "domicilio": {
    "calle": "Av. Insurgentes Sur",
    "numeroExterior": "1234",
    "numeroInterior": "4B",
    "colonia": "Del Valle",
    "municipio": "Benito Juárez",
    "estado": "Ciudad de México",
    "codigoPostal": "03100",
    "pais": "México"
  },
  "informacionLaboral": {
    "ocupacion": "Ingeniero de software",
    "empresa": "Tecnología Mexicana S.A. de C.V.",
    "ingresoMensual": 35000
  },
  "password": "Segura#2024"
}
```

</details>

```json
{
  "cliente": {
    "id": 1,
    "datosPersonales": {
      "nombre": "JUAN",
      "segundoNombre": "CARLOS",
      "apellidoPaterno": "PEREZ",
      "apellidoMaterno": "LOPEZ",
      "fechaNacimiento": "1990-05-15",
      "curp": "PELJ900515HDFRPN09",
      "rfc": "PELJ900515AB1",
      "sexo": "H",
      "nacionalidad": "MEXICANA",
      "estadoCivil": "SOLTERO"
    },
    "contacto": {
      "correo": "juan.perez@correo.com",
      "telefonoMovil": "5512345678",
      "telefonoAlternativo": "5587654321"
    },
    "domicilio": {
      "calle": "Av. Insurgentes Sur",
      "numeroExterior": "1234",
      "numeroInterior": "4B",
      "colonia": "Del Valle",
      "municipio": "Benito Juárez",
      "estado": "Ciudad de México",
      "codigoPostal": "03100",
      "pais": "México"
    },
    "informacionLaboral": {
      "ocupacion": "Ingeniero de software",
      "empresa": "Tecnología Mexicana S.A. de C.V.",
      "ingresoMensual": 35000
    },
    "activo": true,
    "fechaRegistro": "2026-12-01T10:04:19.944616-06:00",
    "fechaActualizacion": "2026-12-01T10:04:19.944616-06:00",
    "fechaBaja": null
  },
  "cuenta": {
    "id": 1,
    "numeroCuenta": "8571271132",
    "clienteId": 1,
    "saldo": 0,
    "estatus": "ACTIVA",
    "fechaApertura": "2026-12-01T10:04:20.042265-06:00",
    "fechaActualizacion": "2026-12-01T10:04:20.042265-06:00"
  },
  "usuario": {
    "id": 1,
    "clienteId": 1,
    "correo": "juan.perez@correo.com",
    "activo": true,
    "fechaCreacion": "2026-12-01T10:04:20.145479-06:00",
    "fechaActualizacion": "2026-12-01T10:04:20.145479-06:00",
    "ultimoAcceso": null
  }
}
```

### ✅ Registrar duplicado (409)

`POST /clientes` → **409** (esperado 409) · 40 ms

<details><summary>Petición</summary>

```json
{
  "datosPersonales": {
    "nombre": "Juan",
    "segundoNombre": "Carlos",
    "apellidoPaterno": "Pérez",
    "apellidoMaterno": "López",
    "fechaNacimiento": "1990-05-15",
    "curp": "PELJ900515HDFRPN09",
    "rfc": "PELJ900515AB1",
    "sexo": "H",
    "nacionalidad": "Mexicana",
    "estadoCivil": "SOLTERO"
  },
  "contacto": {
    "correo": "juan.perez@correo.com",
    "telefonoMovil": "5512345678",
    "telefonoAlternativo": "5587654321"
  },
  "domicilio": {
    "calle": "Av. Insurgentes Sur",
    "numeroExterior": "1234",
    "numeroInterior": "4B",
    "colonia": "Del Valle",
    "municipio": "Benito Juárez",
    "estado": "Ciudad de México",
    "codigoPostal": "03100",
    "pais": "México"
  },
  "informacionLaboral": {
    "ocupacion": "Ingeniero de software",
    "empresa": "Tecnología Mexicana S.A. de C.V.",
    "ingresoMensual": 35000
  },
  "password": "Segura#2024"
}
```

</details>

```json
{
  "codigo": 1,
  "mensaje": "El cliente ya está registrado",
  "tipo": "CLIENTE_YA_REGISTRADO",
  "ruta": "/clientes",
  "fecha": "2026-12-01T16:04:20.2648Z"
}
```

### ✅ Registrar con datos inválidos (400)

`POST /clientes` → **400** (esperado 400) · 32 ms

<details><summary>Petición</summary>

```json
{
  "datosPersonales": {
    "nombre": "Juan",
    "segundoNombre": "Carlos",
    "apellidoPaterno": "Pérez",
    "apellidoMaterno": "López",
    "fechaNacimiento": "2015-01-01",
    "curp": "ABC",
    "rfc": "PELJ900515AB1",
    "sexo": "H",
    "nacionalidad": "Mexicana",
    "estadoCivil": "SOLTERO"
  },
  "contacto": {
    "correo": "juan.perez@correo.com",
    "telefonoMovil": "55-1234",
    "telefonoAlternativo": "5587654321"
  },
  "domicilio": {
    "calle": "Av. Insurgentes Sur",
    "numeroExterior": "1234",
    "numeroInterior": "4B",
    "colonia": "Del Valle",
    "municipio": "Benito Juárez",
    "estado": "Ciudad de México",
    "codigoPostal": "031",
    "pais": "México"
  },
  "informacionLaboral": {
    "ocupacion": "Ingeniero de software",
    "empresa": "Tecnología Mexicana S.A. de C.V.",
    "ingresoMensual": 35000
  },
  "password": "Segura#2024"
}
```

</details>

```json
{
  "codigo": 1,
  "mensaje": "La petición contiene datos inválidos",
  "tipo": "ERROR_VALIDACION",
  "errores": [
    {
      "campo": "contacto.telefonoMovil",
      "mensaje": "debe contener exactamente 10 dígitos"
    },
    {
      "campo": "datosPersonales.curp",
      "mensaje": "debe contener exactamente 18 caracteres"
    },
    {
      "campo": "datosPersonales.curp",
      "mensaje": "no tiene un formato de CURP válido"
    },
    {
      "campo": "datosPersonales.fechaNacimiento",
      "mensaje": "el cliente debe ser mayor de edad (18 años o más)"
    },
    {
      "campo": "domicilio.codigoPostal",
      "mensaje": "debe contener exactamente 5 dígitos"
    }
  ],
  "ruta": "/clientes",
  "fecha": "2026-12-01T16:04:20.309192Z"
}
```

### ✅ Registrar con contraseña débil (400)

`POST /clientes` → **400** (esperado 400) · 20 ms

<details><summary>Petición</summary>

```json
{
  "datosPersonales": {
    "nombre": "Juan",
    "segundoNombre": "Carlos",
    "apellidoPaterno": "Pérez",
    "apellidoMaterno": "López",
    "fechaNacimiento": "1990-05-15",
    "curp": "GOMA850220MJCMRN05",
    "rfc": "GOMA850220XY2",
    "sexo": "H",
    "nacionalidad": "Mexicana",
    "estadoCivil": "SOLTERO"
  },
  "contacto": {
    "correo": "ana.gomez@correo.com",
    "telefonoMovil": "5512345678",
    "telefonoAlternativo": "5587654321"
  },
  "domicilio": {
    "calle": "Av. Insurgentes Sur",
    "numeroExterior": "1234",
    "numeroInterior": "4B",
    "colonia": "Del Valle",
    "municipio": "Benito Juárez",
    "estado": "Ciudad de México",
    "codigoPostal": "03100",
    "pais": "México"
  },
  "informacionLaboral": {
    "ocupacion": "Ingeniero de software",
    "empresa": "Tecnología Mexicana S.A. de C.V.",
    "ingresoMensual": 35000
  },
  "password": "debil"
}
```

</details>

```json
{
  "codigo": 1,
  "mensaje": "La contraseña no cumple la política de seguridad",
  "tipo": "CONTRASENA_INVALIDA",
  "errores": [
    {
      "campo": "password",
      "mensaje": "Debe tener al menos 8 caracteres"
    },
    {
      "campo": "password",
      "mensaje": "Debe contener al menos una letra mayúscula"
    },
    {
      "campo": "password",
      "mensaje": "Debe contener al menos un número"
    },
    {
      "campo": "password",
      "mensaje": "Debe contener al menos un carácter especial"
    }
  ],
  "ruta": "/clientes",
  "fecha": "2026-12-01T16:04:20.3407483Z"
}
```

### ✅ Login

`POST /auth/login` → **200** (esperado 200) · 234 ms

<details><summary>Petición</summary>

```json
{
  "correo": "juan.perez@correo.com",
  "password": "Segura#2024"
}
```

</details>

```json
{
  "token": "eyJ…(token JWT enmascarado)…",
  "tipo": "Bearer",
  "expiraEn": 3600,
  "usuario": {
    "id": 1,
    "clienteId": 1,
    "correo": "juan.perez@correo.com",
    "activo": true,
    "fechaCreacion": "2026-12-01T10:04:20.145479-06:00",
    "fechaActualizacion": "2026-12-01T10:04:20.145479-06:00",
    "ultimoAcceso": "2026-12-01T16:04:20.4963515Z"
  }
}
```

### ✅ Login con contraseña incorrecta (401)

`POST /auth/login` → **401** (esperado 401) · 101 ms

<details><summary>Petición</summary>

```json
{
  "correo": "juan.perez@correo.com",
  "password": "Otra#2024"
}
```

</details>

```json
{
  "codigo": 1,
  "mensaje": "Correo o contraseña incorrectos",
  "tipo": "CREDENCIALES_INVALIDAS",
  "ruta": "/auth/login",
  "fecha": "2026-12-01T16:04:20.6777055Z"
}
```

## 2. Clientes

### ✅ Sin token (401)

`GET /clientes/1` → **401** (esperado 401) · 14 ms

```json
{
  "codigo": 1,
  "mensaje": "Se requiere iniciar sesión: envíe el header Authorization: Bearer <token>",
  "tipo": "NO_AUTENTICADO",
  "ruta": "/clientes/1",
  "fecha": "2026-12-01T16:04:20.6920036Z"
}
```

### ✅ Consultar todos

`GET /clientes?pagina=0&tamanio=20` → **200** (esperado 200) · 121 ms

```json
{
  "contenido": [
    {
      "id": 1,
      "datosPersonales": {
        "nombre": "JUAN",
        "segundoNombre": "CARLOS",
        "apellidoPaterno": "PEREZ",
        "apellidoMaterno": "LOPEZ",
        "fechaNacimiento": "1990-05-15",
        "curp": "PELJ900515HDFRPN09",
        "rfc": "PELJ900515AB1",
        "sexo": "H",
        "nacionalidad": "MEXICANA",
        "estadoCivil": "SOLTERO"
      },
      "contacto": {
        "correo": "juan.perez@correo.com",
        "telefonoMovil": "5512345678",
        "telefonoAlternativo": "5587654321"
      },
      "domicilio": {
        "calle": "Av. Insurgentes Sur",
        "numeroExterior": "1234",
        "numeroInterior": "4B",
        "colonia": "Del Valle",
        "municipio": "Benito Juárez",
        "estado": "Ciudad de México",
        "codigoPostal": "03100",
        "pais": "México"
      },
      "informacionLaboral": {
        "ocupacion": "Ingeniero de software",
        "empresa": "Tecnología Mexicana S.A. de C.V.",
        "ingresoMensual": 35000
      },
      "activo": true,
      "fechaRegistro": "2026-12-01T10:04:19.944616-06:00",
      "fechaActualizacion": "2026-12-01T10:04:19.944616-06:00",
      "fechaBaja": null
    }
  ],
  "pagina": 0,
  "tamanio": 20,
  "totalElementos": 1,
  "totalPaginas": 1
}
```

### ✅ Por id

`GET /clientes/1` → **200** (esperado 200) · 26 ms

```json
{
  "id": 1,
  "datosPersonales": {
    "nombre": "JUAN",
    "segundoNombre": "CARLOS",
    "apellidoPaterno": "PEREZ",
    "apellidoMaterno": "LOPEZ",
    "fechaNacimiento": "1990-05-15",
    "curp": "PELJ900515HDFRPN09",
    "rfc": "PELJ900515AB1",
    "sexo": "H",
    "nacionalidad": "MEXICANA",
    "estadoCivil": "SOLTERO"
  },
  "contacto": {
    "correo": "juan.perez@correo.com",
    "telefonoMovil": "5512345678",
    "telefonoAlternativo": "5587654321"
  },
  "domicilio": {
    "calle": "Av. Insurgentes Sur",
    "numeroExterior": "1234",
    "numeroInterior": "4B",
    "colonia": "Del Valle",
    "municipio": "Benito Juárez",
    "estado": "Ciudad de México",
    "codigoPostal": "03100",
    "pais": "México"
  },
  "informacionLaboral": {
    "ocupacion": "Ingeniero de software",
    "empresa": "Tecnología Mexicana S.A. de C.V.",
    "ingresoMensual": 35000
  },
  "activo": true,
  "fechaRegistro": "2026-12-01T10:04:19.944616-06:00",
  "fechaActualizacion": "2026-12-01T10:04:19.944616-06:00",
  "fechaBaja": null
}
```

### ✅ Por nombre

`GET /clientes?nombre=juan` → **200** (esperado 200) · 29 ms

```json
{
  "contenido": [
    {
      "id": 1,
      "datosPersonales": {
        "nombre": "JUAN",
        "segundoNombre": "CARLOS",
        "apellidoPaterno": "PEREZ",
        "apellidoMaterno": "LOPEZ",
        "fechaNacimiento": "1990-05-15",
        "curp": "PELJ900515HDFRPN09",
        "rfc": "PELJ900515AB1",
        "sexo": "H",
        "nacionalidad": "MEXICANA",
        "estadoCivil": "SOLTERO"
      },
      "contacto": {
        "correo": "juan.perez@correo.com",
        "telefonoMovil": "5512345678",
        "telefonoAlternativo": "5587654321"
      },
      "domicilio": {
        "calle": "Av. Insurgentes Sur",
        "numeroExterior": "1234",
        "numeroInterior": "4B",
        "colonia": "Del Valle",
        "municipio": "Benito Juárez",
        "estado": "Ciudad de México",
        "codigoPostal": "03100",
        "pais": "México"
      },
      "informacionLaboral": {
        "ocupacion": "Ingeniero de software",
        "empresa": "Tecnología Mexicana S.A. de C.V.",
        "ingresoMensual": 35000
      },
      "activo": true,
      "fechaRegistro": "2026-12-01T10:04:19.944616-06:00",
      "fechaActualizacion": "2026-12-01T10:04:19.944616-06:00",
      "fechaBaja": null
    }
  ],
  "pagina": 0,
  "tamanio": 20,
  "totalElementos": 1,
  "totalPaginas": 1
}
```

### ✅ Por apellido paterno

`GET /clientes?apellidoPaterno=perez` → **200** (esperado 200) · 16 ms

```json
{
  "contenido": [
    {
      "id": 1,
      "datosPersonales": {
        "nombre": "JUAN",
        "segundoNombre": "CARLOS",
        "apellidoPaterno": "PEREZ",
        "apellidoMaterno": "LOPEZ",
        "fechaNacimiento": "1990-05-15",
        "curp": "PELJ900515HDFRPN09",
        "rfc": "PELJ900515AB1",
        "sexo": "H",
        "nacionalidad": "MEXICANA",
        "estadoCivil": "SOLTERO"
      },
      "contacto": {
        "correo": "juan.perez@correo.com",
        "telefonoMovil": "5512345678",
        "telefonoAlternativo": "5587654321"
      },
      "domicilio": {
        "calle": "Av. Insurgentes Sur",
        "numeroExterior": "1234",
        "numeroInterior": "4B",
        "colonia": "Del Valle",
        "municipio": "Benito Juárez",
        "estado": "Ciudad de México",
        "codigoPostal": "03100",
        "pais": "México"
      },
      "informacionLaboral": {
        "ocupacion": "Ingeniero de software",
        "empresa": "Tecnología Mexicana S.A. de C.V.",
        "ingresoMensual": 35000
      },
      "activo": true,
      "fechaRegistro": "2026-12-01T10:04:19.944616-06:00",
      "fechaActualizacion": "2026-12-01T10:04:19.944616-06:00",
      "fechaBaja": null
    }
  ],
  "pagina": 0,
  "tamanio": 20,
  "totalElementos": 1,
  "totalPaginas": 1
}
```

### ✅ Por apellido materno

`GET /clientes?apellidoMaterno=lopez` → **200** (esperado 200) · 14 ms

```json
{
  "contenido": [
    {
      "id": 1,
      "datosPersonales": {
        "nombre": "JUAN",
        "segundoNombre": "CARLOS",
        "apellidoPaterno": "PEREZ",
        "apellidoMaterno": "LOPEZ",
        "fechaNacimiento": "1990-05-15",
        "curp": "PELJ900515HDFRPN09",
        "rfc": "PELJ900515AB1",
        "sexo": "H",
        "nacionalidad": "MEXICANA",
        "estadoCivil": "SOLTERO"
      },
      "contacto": {
        "correo": "juan.perez@correo.com",
        "telefonoMovil": "5512345678",
        "telefonoAlternativo": "5587654321"
      },
      "domicilio": {
        "calle": "Av. Insurgentes Sur",
        "numeroExterior": "1234",
        "numeroInterior": "4B",
        "colonia": "Del Valle",
        "municipio": "Benito Juárez",
        "estado": "Ciudad de México",
        "codigoPostal": "03100",
        "pais": "México"
      },
      "informacionLaboral": {
        "ocupacion": "Ingeniero de software",
        "empresa": "Tecnología Mexicana S.A. de C.V.",
        "ingresoMensual": 35000
      },
      "activo": true,
      "fechaRegistro": "2026-12-01T10:04:19.944616-06:00",
      "fechaActualizacion": "2026-12-01T10:04:19.944616-06:00",
      "fechaBaja": null
    }
  ],
  "pagina": 0,
  "tamanio": 20,
  "totalElementos": 1,
  "totalPaginas": 1
}
```

### ✅ Por CURP

`GET /clientes?curp=PELJ900515HDFRPN09` → **200** (esperado 200) · 23 ms

```json
{
  "id": 1,
  "datosPersonales": {
    "nombre": "JUAN",
    "segundoNombre": "CARLOS",
    "apellidoPaterno": "PEREZ",
    "apellidoMaterno": "LOPEZ",
    "fechaNacimiento": "1990-05-15",
    "curp": "PELJ900515HDFRPN09",
    "rfc": "PELJ900515AB1",
    "sexo": "H",
    "nacionalidad": "MEXICANA",
    "estadoCivil": "SOLTERO"
  },
  "contacto": {
    "correo": "juan.perez@correo.com",
    "telefonoMovil": "5512345678",
    "telefonoAlternativo": "5587654321"
  },
  "domicilio": {
    "calle": "Av. Insurgentes Sur",
    "numeroExterior": "1234",
    "numeroInterior": "4B",
    "colonia": "Del Valle",
    "municipio": "Benito Juárez",
    "estado": "Ciudad de México",
    "codigoPostal": "03100",
    "pais": "México"
  },
  "informacionLaboral": {
    "ocupacion": "Ingeniero de software",
    "empresa": "Tecnología Mexicana S.A. de C.V.",
    "ingresoMensual": 35000
  },
  "activo": true,
  "fechaRegistro": "2026-12-01T10:04:19.944616-06:00",
  "fechaActualizacion": "2026-12-01T10:04:19.944616-06:00",
  "fechaBaja": null
}
```

### ✅ Por RFC

`GET /clientes?rfc=PELJ900515AB1` → **200** (esperado 200) · 22 ms

```json
{
  "id": 1,
  "datosPersonales": {
    "nombre": "JUAN",
    "segundoNombre": "CARLOS",
    "apellidoPaterno": "PEREZ",
    "apellidoMaterno": "LOPEZ",
    "fechaNacimiento": "1990-05-15",
    "curp": "PELJ900515HDFRPN09",
    "rfc": "PELJ900515AB1",
    "sexo": "H",
    "nacionalidad": "MEXICANA",
    "estadoCivil": "SOLTERO"
  },
  "contacto": {
    "correo": "juan.perez@correo.com",
    "telefonoMovil": "5512345678",
    "telefonoAlternativo": "5587654321"
  },
  "domicilio": {
    "calle": "Av. Insurgentes Sur",
    "numeroExterior": "1234",
    "numeroInterior": "4B",
    "colonia": "Del Valle",
    "municipio": "Benito Juárez",
    "estado": "Ciudad de México",
    "codigoPostal": "03100",
    "pais": "México"
  },
  "informacionLaboral": {
    "ocupacion": "Ingeniero de software",
    "empresa": "Tecnología Mexicana S.A. de C.V.",
    "ingresoMensual": 35000
  },
  "activo": true,
  "fechaRegistro": "2026-12-01T10:04:19.944616-06:00",
  "fechaActualizacion": "2026-12-01T10:04:19.944616-06:00",
  "fechaBaja": null
}
```

### ✅ Por correo

`GET /clientes?correo=juan.perez@correo.com` → **200** (esperado 200) · 14 ms

```json
{
  "id": 1,
  "datosPersonales": {
    "nombre": "JUAN",
    "segundoNombre": "CARLOS",
    "apellidoPaterno": "PEREZ",
    "apellidoMaterno": "LOPEZ",
    "fechaNacimiento": "1990-05-15",
    "curp": "PELJ900515HDFRPN09",
    "rfc": "PELJ900515AB1",
    "sexo": "H",
    "nacionalidad": "MEXICANA",
    "estadoCivil": "SOLTERO"
  },
  "contacto": {
    "correo": "juan.perez@correo.com",
    "telefonoMovil": "5512345678",
    "telefonoAlternativo": "5587654321"
  },
  "domicilio": {
    "calle": "Av. Insurgentes Sur",
    "numeroExterior": "1234",
    "numeroInterior": "4B",
    "colonia": "Del Valle",
    "municipio": "Benito Juárez",
    "estado": "Ciudad de México",
    "codigoPostal": "03100",
    "pais": "México"
  },
  "informacionLaboral": {
    "ocupacion": "Ingeniero de software",
    "empresa": "Tecnología Mexicana S.A. de C.V.",
    "ingresoMensual": 35000
  },
  "activo": true,
  "fechaRegistro": "2026-12-01T10:04:19.944616-06:00",
  "fechaActualizacion": "2026-12-01T10:04:19.944616-06:00",
  "fechaBaja": null
}
```

### ✅ Por número de cuenta

`GET /clientes?numeroCuenta=8571271132` → **200** (esperado 200) · 19 ms

```json
{
  "id": 1,
  "datosPersonales": {
    "nombre": "JUAN",
    "segundoNombre": "CARLOS",
    "apellidoPaterno": "PEREZ",
    "apellidoMaterno": "LOPEZ",
    "fechaNacimiento": "1990-05-15",
    "curp": "PELJ900515HDFRPN09",
    "rfc": "PELJ900515AB1",
    "sexo": "H",
    "nacionalidad": "MEXICANA",
    "estadoCivil": "SOLTERO"
  },
  "contacto": {
    "correo": "juan.perez@correo.com",
    "telefonoMovil": "5512345678",
    "telefonoAlternativo": "5587654321"
  },
  "domicilio": {
    "calle": "Av. Insurgentes Sur",
    "numeroExterior": "1234",
    "numeroInterior": "4B",
    "colonia": "Del Valle",
    "municipio": "Benito Juárez",
    "estado": "Ciudad de México",
    "codigoPostal": "03100",
    "pais": "México"
  },
  "informacionLaboral": {
    "ocupacion": "Ingeniero de software",
    "empresa": "Tecnología Mexicana S.A. de C.V.",
    "ingresoMensual": 35000
  },
  "activo": true,
  "fechaRegistro": "2026-12-01T10:04:19.944616-06:00",
  "fechaActualizacion": "2026-12-01T10:04:19.944616-06:00",
  "fechaBaja": null
}
```

### ✅ Clientes activos

`GET /clientes?activo=true` → **200** (esperado 200) · 18 ms

```json
{
  "contenido": [
    {
      "id": 1,
      "datosPersonales": {
        "nombre": "JUAN",
        "segundoNombre": "CARLOS",
        "apellidoPaterno": "PEREZ",
        "apellidoMaterno": "LOPEZ",
        "fechaNacimiento": "1990-05-15",
        "curp": "PELJ900515HDFRPN09",
        "rfc": "PELJ900515AB1",
        "sexo": "H",
        "nacionalidad": "MEXICANA",
        "estadoCivil": "SOLTERO"
      },
      "contacto": {
        "correo": "juan.perez@correo.com",
        "telefonoMovil": "5512345678",
        "telefonoAlternativo": "5587654321"
      },
      "domicilio": {
        "calle": "Av. Insurgentes Sur",
        "numeroExterior": "1234",
        "numeroInterior": "4B",
        "colonia": "Del Valle",
        "municipio": "Benito Juárez",
        "estado": "Ciudad de México",
        "codigoPostal": "03100",
        "pais": "México"
      },
      "informacionLaboral": {
        "ocupacion": "Ingeniero de software",
        "empresa": "Tecnología Mexicana S.A. de C.V.",
        "ingresoMensual": 35000
      },
      "activo": true,
      "fechaRegistro": "2026-12-01T10:04:19.944616-06:00",
      "fechaActualizacion": "2026-12-01T10:04:19.944616-06:00",
      "fechaBaja": null
    }
  ],
  "pagina": 0,
  "tamanio": 20,
  "totalElementos": 1,
  "totalPaginas": 1
}
```

### ✅ Registrados en un rango de fechas

`GET /clientes?fechaDesde=2026-01-01&fechaHasta=2026-12-31` → **200** (esperado 200) · 29 ms

```json
{
  "contenido": [
    {
      "id": 1,
      "datosPersonales": {
        "nombre": "JUAN",
        "segundoNombre": "CARLOS",
        "apellidoPaterno": "PEREZ",
        "apellidoMaterno": "LOPEZ",
        "fechaNacimiento": "1990-05-15",
        "curp": "PELJ900515HDFRPN09",
        "rfc": "PELJ900515AB1",
        "sexo": "H",
        "nacionalidad": "MEXICANA",
        "estadoCivil": "SOLTERO"
      },
      "contacto": {
        "correo": "juan.perez@correo.com",
        "telefonoMovil": "5512345678",
        "telefonoAlternativo": "5587654321"
      },
      "domicilio": {
        "calle": "Av. Insurgentes Sur",
        "numeroExterior": "1234",
        "numeroInterior": "4B",
        "colonia": "Del Valle",
        "municipio": "Benito Juárez",
        "estado": "Ciudad de México",
        "codigoPostal": "03100",
        "pais": "México"
      },
      "informacionLaboral": {
        "ocupacion": "Ingeniero de software",
        "empresa": "Tecnología Mexicana S.A. de C.V.",
        "ingresoMensual": 35000
      },
      "activo": true,
      "fechaRegistro": "2026-12-01T10:04:19.944616-06:00",
      "fechaActualizacion": "2026-12-01T10:04:19.944616-06:00",
      "fechaBaja": null
    }
  ],
  "pagina": 0,
  "tamanio": 20,
  "totalElementos": 1,
  "totalPaginas": 1
}
```

### ✅ CURP inexistente (404)

`GET /clientes?curp=GOMA850220MJCMRN05` → **404** (esperado 404) · 20 ms

```json
{
  "codigo": 1,
  "mensaje": "No existe un cliente con la CURP indicada",
  "tipo": "CLIENTE_NO_ENCONTRADO",
  "ruta": "/clientes",
  "fecha": "2026-12-01T16:04:21.0575378Z"
}
```

### ✅ Actualizar parcialmente

`PATCH /clientes/1` → **200** (esperado 200) · 100 ms

<details><summary>Petición</summary>

```json
{
  "contacto": {
    "telefonoAlternativo": "5511112222"
  },
  "domicilio": {
    "codigoPostal": "06600"
  },
  "informacionLaboral": {
    "ingresoMensual": 42000.5
  }
}
```

</details>

```json
{
  "id": 1,
  "datosPersonales": {
    "nombre": "JUAN",
    "segundoNombre": "CARLOS",
    "apellidoPaterno": "PEREZ",
    "apellidoMaterno": "LOPEZ",
    "fechaNacimiento": "1990-05-15",
    "curp": "PELJ900515HDFRPN09",
    "rfc": "PELJ900515AB1",
    "sexo": "H",
    "nacionalidad": "MEXICANA",
    "estadoCivil": "SOLTERO"
  },
  "contacto": {
    "correo": "juan.perez@correo.com",
    "telefonoMovil": "5512345678",
    "telefonoAlternativo": "5511112222"
  },
  "domicilio": {
    "calle": "Av. Insurgentes Sur",
    "numeroExterior": "1234",
    "numeroInterior": "4B",
    "colonia": "Del Valle",
    "municipio": "Benito Juárez",
    "estado": "Ciudad de México",
    "codigoPostal": "06600",
    "pais": "México"
  },
  "informacionLaboral": {
    "ocupacion": "Ingeniero de software",
    "empresa": "Tecnología Mexicana S.A. de C.V.",
    "ingresoMensual": 42000.5
  },
  "activo": true,
  "fechaRegistro": "2026-12-01T10:04:19.944616-06:00",
  "fechaActualizacion": "2026-12-01T10:04:21.160688-06:00",
  "fechaBaja": null
}
```

### ✅ Intentar modificar CURP (400)

`PATCH /clientes/1` → **400** (esperado 400) · 43 ms

<details><summary>Petición</summary>

```json
{
  "datosPersonales": {
    "curp": "GOMA850220MJCMRN05"
  }
}
```

</details>

```json
{
  "codigo": 1,
  "mensaje": "La petición contiene datos inválidos",
  "tipo": "ERROR_VALIDACION",
  "errores": [
    {
      "campo": "datosPersonales.curp",
      "mensaje": "no se puede modificar"
    }
  ],
  "ruta": "/clientes/1",
  "fecha": "2026-12-01T16:04:21.2075086Z"
}
```

## 3. Cuentas

### ✅ Por número de cuenta

`GET /cuentas/8571271132` → **200** (esperado 200) · 21 ms

```json
{
  "id": 1,
  "numeroCuenta": "8571271132",
  "clienteId": 1,
  "saldo": 0,
  "estatus": "ACTIVA",
  "fechaApertura": "2026-12-01T10:04:20.042265-06:00",
  "fechaActualizacion": "2026-12-01T10:04:20.042265-06:00"
}
```

### ✅ Saldo

`GET /cuentas/8571271132/saldo` → **200** (esperado 200) · 27 ms

```json
{
  "numeroCuenta": "8571271132",
  "saldo": 0,
  "estatus": "ACTIVA"
}
```

### ✅ Cuentas del cliente

`GET /cuentas?clienteId=1` → **200** (esperado 200) · 50 ms

```json
{
  "contenido": [
    {
      "id": 1,
      "numeroCuenta": "8571271132",
      "clienteId": 1,
      "saldo": 0,
      "estatus": "ACTIVA",
      "fechaApertura": "2026-12-01T10:04:20.042265-06:00",
      "fechaActualizacion": "2026-12-01T10:04:20.042265-06:00"
    }
  ],
  "pagina": 0,
  "tamanio": 20,
  "totalElementos": 1,
  "totalPaginas": 1
}
```

### ✅ Cuentas activas

`GET /cuentas?estatus=ACTIVA` → **200** (esperado 200) · 22 ms

```json
{
  "contenido": [
    {
      "id": 1,
      "numeroCuenta": "8571271132",
      "clienteId": 1,
      "saldo": 0,
      "estatus": "ACTIVA",
      "fechaApertura": "2026-12-01T10:04:20.042265-06:00",
      "fechaActualizacion": "2026-12-01T10:04:20.042265-06:00"
    }
  ],
  "pagina": 0,
  "tamanio": 20,
  "totalElementos": 1,
  "totalPaginas": 1
}
```

### ✅ Crear cuenta adicional

`POST /cuentas` → **201** (esperado 201) · 45 ms

<details><summary>Petición</summary>

```json
{
  "clienteId": 1,
  "saldoInicial": 0
}
```

</details>

```json
{
  "id": 2,
  "numeroCuenta": "3014559607",
  "clienteId": 1,
  "saldo": 0,
  "estatus": "ACTIVA",
  "fechaApertura": "2026-12-01T10:04:21.368705-06:00",
  "fechaActualizacion": "2026-12-01T10:04:21.368705-06:00"
}
```

### ✅ Saldo inicial negativo (400)

`POST /cuentas` → **400** (esperado 400) · 14 ms

<details><summary>Petición</summary>

```json
{
  "clienteId": 1,
  "saldoInicial": -5
}
```

</details>

```json
{
  "codigo": 1,
  "mensaje": "La petición contiene datos inválidos",
  "tipo": "ERROR_VALIDACION",
  "errores": [
    {
      "campo": "saldoInicial",
      "mensaje": "no puede ser negativo"
    }
  ],
  "ruta": "/cuentas",
  "fecha": "2026-12-01T16:04:21.3893546Z"
}
```

### ✅ Bloquear cuenta

`PATCH /cuentas/8571271132` → **200** (esperado 200) · 20 ms

<details><summary>Petición</summary>

```json
{
  "estatus": "BLOQUEADA"
}
```

</details>

```json
{
  "id": 1,
  "numeroCuenta": "8571271132",
  "clienteId": 1,
  "saldo": 0,
  "estatus": "BLOQUEADA",
  "fechaApertura": "2026-12-01T10:04:20.042265-06:00",
  "fechaActualizacion": "2026-12-01T10:04:21.412522-06:00"
}
```

### ✅ Reactivar cuenta

`PATCH /cuentas/8571271132` → **200** (esperado 200) · 22 ms

<details><summary>Petición</summary>

```json
{
  "estatus": "ACTIVA"
}
```

</details>

```json
{
  "id": 1,
  "numeroCuenta": "8571271132",
  "clienteId": 1,
  "saldo": 0,
  "estatus": "ACTIVA",
  "fechaApertura": "2026-12-01T10:04:20.042265-06:00",
  "fechaActualizacion": "2026-12-01T10:04:21.432263-06:00"
}
```

## 4. Usuarios

### ✅ Filtrar usuarios

`GET /usuarios/filtro?activo=true` → **200** (esperado 200) · 22 ms

```json
{
  "contenido": [
    {
      "id": 1,
      "clienteId": 1,
      "correo": "juan.perez@correo.com",
      "activo": true,
      "fechaCreacion": "2026-12-01T10:04:20.145479-06:00",
      "fechaActualizacion": "2026-12-01T10:04:20.563793-06:00",
      "ultimoAcceso": "2026-12-01T16:04:20.496352Z"
    }
  ],
  "pagina": 0,
  "tamanio": 20,
  "totalElementos": 1,
  "totalPaginas": 1
}
```

### ✅ Agregar usuario a cliente que ya tiene (409)

`PUT /usuarios/agregar` → **409** (esperado 409) · 29 ms

<details><summary>Petición</summary>

```json
{
  "clienteId": 1,
  "password": "Segura#2024"
}
```

</details>

```json
{
  "codigo": 1,
  "mensaje": "El cliente ya tiene un usuario de acceso",
  "tipo": "USUARIO_YA_REGISTRADO",
  "ruta": "/usuarios/agregar",
  "fecha": "2026-12-01T16:04:21.4910708Z"
}
```

## 5. Baja lógica

### ✅ Dar de baja al cliente

`PATCH /clientes/1` → **200** (esperado 200) · 40 ms

<details><summary>Petición</summary>

```json
{
  "activo": false
}
```

</details>

```json
{
  "id": 1,
  "datosPersonales": {
    "nombre": "JUAN",
    "segundoNombre": "CARLOS",
    "apellidoPaterno": "PEREZ",
    "apellidoMaterno": "LOPEZ",
    "fechaNacimiento": "1990-05-15",
    "curp": "PELJ900515HDFRPN09",
    "rfc": "PELJ900515AB1",
    "sexo": "H",
    "nacionalidad": "MEXICANA",
    "estadoCivil": "SOLTERO"
  },
  "contacto": {
    "correo": "juan.perez@correo.com",
    "telefonoMovil": "5512345678",
    "telefonoAlternativo": "5511112222"
  },
  "domicilio": {
    "calle": "Av. Insurgentes Sur",
    "numeroExterior": "1234",
    "numeroInterior": "4B",
    "colonia": "Del Valle",
    "municipio": "Benito Juárez",
    "estado": "Ciudad de México",
    "codigoPostal": "06600",
    "pais": "México"
  },
  "informacionLaboral": {
    "ocupacion": "Ingeniero de software",
    "empresa": "Tecnología Mexicana S.A. de C.V.",
    "ingresoMensual": 42000.5
  },
  "activo": false,
  "fechaRegistro": "2026-12-01T10:04:19.944616-06:00",
  "fechaActualizacion": "2026-12-01T10:04:21.522614-06:00",
  "fechaBaja": "2026-12-01T16:04:21.5064275Z"
}
```

### ✅ Token de usuario dado de baja (403)

`GET /clientes/1` → **403** (esperado 403) · 10 ms

```json
{
  "codigo": 1,
  "mensaje": "El usuario está inactivo",
  "tipo": "USUARIO_INACTIVO",
  "ruta": "/clientes/1",
  "fecha": "2026-12-01T16:04:21.5434038Z"
}
```

### ✅ Login de usuario inactivo (403)

`POST /auth/login` → **403** (esperado 403) · 136 ms

<details><summary>Petición</summary>

```json
{
  "correo": "juan.perez@correo.com",
  "password": "Segura#2024"
}
```

</details>

```json
{
  "codigo": 1,
  "mensaje": "El usuario está inactivo",
  "tipo": "USUARIO_INACTIVO",
  "ruta": "/auth/login",
  "fecha": "2026-12-01T16:04:21.6792846Z"
}
```
