# Evidencias de pruebas de la API: PostgreSQL 18 local

- Fecha: 2026-12-01T16:14:37.835Z
- URL: `http://localhost:8081`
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

`POST /clientes` → **201** (esperado 201) · 922 ms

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
    "fechaRegistro": "2026-12-01T10:14:36.206901-06:00",
    "fechaActualizacion": "2026-12-01T10:14:36.206901-06:00",
    "fechaBaja": null
  },
  "cuenta": {
    "id": 1,
    "numeroCuenta": "8139438611",
    "clienteId": 1,
    "saldo": 0,
    "estatus": "ACTIVA",
    "fechaApertura": "2026-12-01T10:14:36.281574-06:00",
    "fechaActualizacion": "2026-12-01T10:14:36.281574-06:00"
  },
  "usuario": {
    "id": 1,
    "clienteId": 1,
    "correo": "juan.perez@correo.com",
    "activo": true,
    "fechaCreacion": "2026-12-01T10:14:36.391303-06:00",
    "fechaActualizacion": "2026-12-01T10:14:36.391303-06:00",
    "ultimoAcceso": null
  }
}
```

### ✅ Registrar duplicado (409)

`POST /clientes` → **409** (esperado 409) · 37 ms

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
  "fecha": "2026-12-01T16:14:36.4807395Z"
}
```

### ✅ Registrar con datos inválidos (400)

`POST /clientes` → **400** (esperado 400) · 24 ms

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
  "fecha": "2026-12-01T16:14:36.5224714Z"
}
```

### ✅ Registrar con contraseña débil (400)

`POST /clientes` → **400** (esperado 400) · 15 ms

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
  "fecha": "2026-12-01T16:14:36.5424054Z"
}
```

### ✅ Login

`POST /auth/login` → **200** (esperado 200) · 195 ms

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
    "fechaCreacion": "2026-12-01T16:14:36.391303Z",
    "fechaActualizacion": "2026-12-01T16:14:36.391303Z",
    "ultimoAcceso": "2026-12-01T16:14:36.6923358Z"
  }
}
```

### ✅ Login con contraseña incorrecta (401)

`POST /auth/login` → **401** (esperado 401) · 109 ms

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
  "fecha": "2026-12-01T16:14:36.8497152Z"
}
```

## 2. Clientes

### ✅ Sin token (401)

`GET /clientes/1` → **401** (esperado 401) · 8 ms

```json
{
  "codigo": 1,
  "mensaje": "Se requiere iniciar sesión: envíe el header Authorization: Bearer <token>",
  "tipo": "NO_AUTENTICADO",
  "ruta": "/clientes/1",
  "fecha": "2026-12-01T16:14:36.8592515Z"
}
```

### ✅ Consultar todos

`GET /clientes?pagina=0&tamanio=20` → **200** (esperado 200) · 180 ms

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
      "fechaRegistro": "2026-12-01T16:14:36.206901Z",
      "fechaActualizacion": "2026-12-01T16:14:36.206901Z",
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

`GET /clientes/1` → **200** (esperado 200) · 51 ms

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
  "fechaRegistro": "2026-12-01T16:14:36.206901Z",
  "fechaActualizacion": "2026-12-01T16:14:36.206901Z",
  "fechaBaja": null
}
```

### ✅ Por nombre

`GET /clientes?nombre=juan` → **200** (esperado 200) · 45 ms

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
      "fechaRegistro": "2026-12-01T16:14:36.206901Z",
      "fechaActualizacion": "2026-12-01T16:14:36.206901Z",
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

`GET /clientes?apellidoPaterno=perez` → **200** (esperado 200) · 23 ms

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
      "fechaRegistro": "2026-12-01T16:14:36.206901Z",
      "fechaActualizacion": "2026-12-01T16:14:36.206901Z",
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

`GET /clientes?apellidoMaterno=lopez` → **200** (esperado 200) · 19 ms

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
      "fechaRegistro": "2026-12-01T16:14:36.206901Z",
      "fechaActualizacion": "2026-12-01T16:14:36.206901Z",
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

`GET /clientes?curp=PELJ900515HDFRPN09` → **200** (esperado 200) · 21 ms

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
  "fechaRegistro": "2026-12-01T16:14:36.206901Z",
  "fechaActualizacion": "2026-12-01T16:14:36.206901Z",
  "fechaBaja": null
}
```

### ✅ Por RFC

`GET /clientes?rfc=PELJ900515AB1` → **200** (esperado 200) · 21 ms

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
  "fechaRegistro": "2026-12-01T16:14:36.206901Z",
  "fechaActualizacion": "2026-12-01T16:14:36.206901Z",
  "fechaBaja": null
}
```

### ✅ Por correo

`GET /clientes?correo=juan.perez@correo.com` → **200** (esperado 200) · 18 ms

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
  "fechaRegistro": "2026-12-01T16:14:36.206901Z",
  "fechaActualizacion": "2026-12-01T16:14:36.206901Z",
  "fechaBaja": null
}
```

### ✅ Por número de cuenta

`GET /clientes?numeroCuenta=8139438611` → **200** (esperado 200) · 16 ms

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
  "fechaRegistro": "2026-12-01T16:14:36.206901Z",
  "fechaActualizacion": "2026-12-01T16:14:36.206901Z",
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
      "fechaRegistro": "2026-12-01T16:14:36.206901Z",
      "fechaActualizacion": "2026-12-01T16:14:36.206901Z",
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

`GET /clientes?fechaDesde=2026-01-01&fechaHasta=2026-12-31` → **200** (esperado 200) · 18 ms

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
      "fechaRegistro": "2026-12-01T16:14:36.206901Z",
      "fechaActualizacion": "2026-12-01T16:14:36.206901Z",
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

`GET /clientes?curp=GOMA850220MJCMRN05` → **404** (esperado 404) · 13 ms

```json
{
  "codigo": 1,
  "mensaje": "No existe un cliente con la CURP indicada",
  "tipo": "CLIENTE_NO_ENCONTRADO",
  "ruta": "/clientes",
  "fecha": "2026-12-01T16:14:37.3195409Z"
}
```

### ✅ Actualizar parcialmente

`PATCH /clientes/1` → **200** (esperado 200) · 85 ms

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
  "fechaRegistro": "2026-12-01T16:14:36.206901Z",
  "fechaActualizacion": "2026-12-01T10:14:37.393841-06:00",
  "fechaBaja": null
}
```

### ✅ Intentar modificar CURP (400)

`PATCH /clientes/1` → **400** (esperado 400) · 34 ms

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
  "fecha": "2026-12-01T16:14:37.4392754Z"
}
```

## 3. Cuentas

### ✅ Por número de cuenta

`GET /cuentas/8139438611` → **200** (esperado 200) · 20 ms

```json
{
  "id": 1,
  "numeroCuenta": "8139438611",
  "clienteId": 1,
  "saldo": 0,
  "estatus": "ACTIVA",
  "fechaApertura": "2026-12-01T16:14:36.281574Z",
  "fechaActualizacion": "2026-12-01T16:14:36.281574Z"
}
```

### ✅ Saldo

`GET /cuentas/8139438611/saldo` → **200** (esperado 200) · 28 ms

```json
{
  "numeroCuenta": "8139438611",
  "saldo": 0,
  "estatus": "ACTIVA"
}
```

### ✅ Cuentas del cliente

`GET /cuentas?clienteId=1` → **200** (esperado 200) · 44 ms

```json
{
  "contenido": [
    {
      "id": 1,
      "numeroCuenta": "8139438611",
      "clienteId": 1,
      "saldo": 0,
      "estatus": "ACTIVA",
      "fechaApertura": "2026-12-01T16:14:36.281574Z",
      "fechaActualizacion": "2026-12-01T16:14:36.281574Z"
    }
  ],
  "pagina": 0,
  "tamanio": 20,
  "totalElementos": 1,
  "totalPaginas": 1
}
```

### ✅ Cuentas activas

`GET /cuentas?estatus=ACTIVA` → **200** (esperado 200) · 14 ms

```json
{
  "contenido": [
    {
      "id": 1,
      "numeroCuenta": "8139438611",
      "clienteId": 1,
      "saldo": 0,
      "estatus": "ACTIVA",
      "fechaApertura": "2026-12-01T16:14:36.281574Z",
      "fechaActualizacion": "2026-12-01T16:14:36.281574Z"
    }
  ],
  "pagina": 0,
  "tamanio": 20,
  "totalElementos": 1,
  "totalPaginas": 1
}
```

### ✅ Crear cuenta adicional

`POST /cuentas` → **201** (esperado 201) · 23 ms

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
  "numeroCuenta": "7495523677",
  "clienteId": 1,
  "saldo": 0,
  "estatus": "ACTIVA",
  "fechaApertura": "2026-12-01T10:14:37.570585-06:00",
  "fechaActualizacion": "2026-12-01T10:14:37.570585-06:00"
}
```

### ✅ Saldo inicial negativo (400)

`POST /cuentas` → **400** (esperado 400) · 11 ms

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
  "fecha": "2026-12-01T16:14:37.5840585Z"
}
```

### ✅ Bloquear cuenta

`PATCH /cuentas/8139438611` → **200** (esperado 200) · 20 ms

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
  "numeroCuenta": "8139438611",
  "clienteId": 1,
  "saldo": 0,
  "estatus": "BLOQUEADA",
  "fechaApertura": "2026-12-01T16:14:36.281574Z",
  "fechaActualizacion": "2026-12-01T10:14:37.602795-06:00"
}
```

### ✅ Reactivar cuenta

`PATCH /cuentas/8139438611` → **200** (esperado 200) · 18 ms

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
  "numeroCuenta": "8139438611",
  "clienteId": 1,
  "saldo": 0,
  "estatus": "ACTIVA",
  "fechaApertura": "2026-12-01T16:14:36.281574Z",
  "fechaActualizacion": "2026-12-01T10:14:37.621593-06:00"
}
```

## 4. Usuarios

### ✅ Filtrar usuarios

`GET /usuarios/filtro?activo=true` → **200** (esperado 200) · 18 ms

```json
{
  "contenido": [
    {
      "id": 1,
      "clienteId": 1,
      "correo": "juan.perez@correo.com",
      "activo": true,
      "fechaCreacion": "2026-12-01T16:14:36.391303Z",
      "fechaActualizacion": "2026-12-01T16:14:36.727195Z",
      "ultimoAcceso": "2026-12-01T16:14:36.692336Z"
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
  "fecha": "2026-12-01T16:14:37.6715712Z"
}
```

## 5. Baja lógica

### ✅ Dar de baja al cliente

`PATCH /clientes/1` → **200** (esperado 200) · 33 ms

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
  "fechaRegistro": "2026-12-01T16:14:36.206901Z",
  "fechaActualizacion": "2026-12-01T10:14:37.693932-06:00",
  "fechaBaja": "2026-12-01T16:14:37.684051Z"
}
```

### ✅ Token de usuario dado de baja (403)

`GET /clientes/1` → **403** (esperado 403) · 6 ms

```json
{
  "codigo": 1,
  "mensaje": "El usuario está inactivo",
  "tipo": "USUARIO_INACTIVO",
  "ruta": "/clientes/1",
  "fecha": "2026-12-01T16:14:37.7097618Z"
}
```

### ✅ Login de usuario inactivo (403)

`POST /auth/login` → **403** (esperado 403) · 97 ms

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
  "fecha": "2026-12-01T16:14:37.8090513Z"
}
```
