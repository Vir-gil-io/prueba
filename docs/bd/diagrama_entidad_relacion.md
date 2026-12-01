# Diagrama entidad-relación

GitHub dibuja el diagrama automáticamente. Fuente: `src/main/resources/db/migration/V2__onboarding_clientes.sql`.

```mermaid
erDiagram
    CLIENTES ||--|| DOMICILIOS : "tiene (1:1)"
    CLIENTES ||--|| USUARIOS : "accede con (1:1)"
    CLIENTES ||--o{ CUENTAS : "es titular de (1:N)"

    CLIENTES {
        INTEGER id PK "identity"
        INTEGER version "bloqueo optimista"
        TIMESTAMPTZ fecha_registro "indice"
        TIMESTAMPTZ fecha_actualizacion
        TIMESTAMPTZ fecha_baja "NULL si activo"
        DATE fecha_nacimiento "mayor de edad"
        BOOLEAN activo "baja logica"
        CHAR_1 sexo "H, M, X"
        NUMERIC_12_2 ingreso_mensual "mayor a 0"
        VARCHAR_50 nombre "indice"
        VARCHAR_50 segundo_nombre "opcional"
        VARCHAR_50 apellido_paterno "indice"
        VARCHAR_50 apellido_materno "indice"
        VARCHAR_18 curp UK "regex RENAPO"
        VARCHAR_13 rfc UK "12 o 13"
        VARCHAR_50 nacionalidad
        VARCHAR_11 estado_civil "catalogo"
        VARCHAR_100 correo UK "minusculas"
        VARCHAR_10 telefono_movil "10 digitos"
        VARCHAR_10 telefono_alternativo "opcional"
        VARCHAR_60 ocupacion
        VARCHAR_100 empresa
    }

    DOMICILIOS {
        INTEGER cliente_id PK,FK "comparte PK con clientes"
        TIMESTAMPTZ fecha_actualizacion
        VARCHAR_5 codigo_postal "5 digitos"
        VARCHAR_100 calle
        VARCHAR_10 numero_exterior
        VARCHAR_10 numero_interior "opcional"
        VARCHAR_80 colonia
        VARCHAR_80 municipio
        VARCHAR_50 estado
        VARCHAR_50 pais
    }

    CUENTAS {
        BIGINT id PK "identity"
        TIMESTAMPTZ fecha_apertura
        TIMESTAMPTZ fecha_actualizacion
        INTEGER cliente_id FK "indice, ON DELETE RESTRICT"
        INTEGER version "bloqueo optimista"
        NUMERIC_15_2 saldo "no negativo"
        VARCHAR_10 numero_cuenta UK "10 digitos, Luhn"
        VARCHAR_10 estatus "ACTIVA, INACTIVA, BLOQUEADA, CANCELADA"
    }

    USUARIOS {
        INTEGER id PK "identity"
        TIMESTAMPTZ fecha_creacion
        TIMESTAMPTZ fecha_actualizacion
        TIMESTAMPTZ ultimo_acceso
        INTEGER cliente_id FK,UK "un usuario por cliente"
        BOOLEAN activo
        VARCHAR_100 correo UK "nombre de usuario"
        VARCHAR_60 password "hash BCrypt"
    }
```

## Relaciones

| Relación | Cardinalidad | Cómo se garantiza en la base |
| --- | --- | --- |
| Cliente – Domicilio | 1 : 1 | `domicilios.cliente_id` es PK y FK a la vez: no pueden existir dos domicilios del mismo cliente. `ON DELETE CASCADE`. |
| Cliente – Usuario | 1 : 1 | `usuarios.cliente_id` tiene `UNIQUE` (`uq_usuarios_cliente`) y FK. |
| Cliente – Cuenta | 1 : N | `cuentas.cliente_id` es FK con índice. `ON DELETE RESTRICT`: la información financiera no se borra en cascada. |

En la práctica nada se borra: la baja es lógica (`clientes.activo = FALSE`, con `fecha_baja`). La restricción
`ck_clientes_baja` impide que haya un cliente inactivo sin fecha de baja, o uno activo con fecha de baja.

## Índices

| Índice | Columnas | Consulta que atiende |
| --- | --- | --- |
| `uq_clientes_curp`, `uq_clientes_rfc`, `uq_clientes_correo` | únicos | Buscar cliente por CURP, RFC o correo, y hacer cumplir la unicidad |
| `ix_clientes_nombre`, `ix_clientes_apellido_paterno`, `ix_clientes_apellido_materno` | B-tree | Búsquedas por nombre y apellidos (valores normalizados) |
| `ix_clientes_fecha_registro` | B-tree | Clientes registrados en un rango de fechas |
| `ix_clientes_activos` | parcial `(id) WHERE activo` (PostgreSQL) | Consultar clientes activos |
| `uq_cuentas_numero_cuenta` | único | Consultar cuenta o saldo por número de cuenta |
| `ix_cuentas_cliente_id` | B-tree sobre la FK | Cuentas de un cliente (PostgreSQL no indexa las FK automáticamente) |
| `ix_cuentas_activas` | parcial `(cliente_id) WHERE estatus = 'ACTIVA'` (PostgreSQL) | Consultar cuentas activas |
| `ix_cuentas_estatus_no_activas` | parcial `(estatus) WHERE estatus <> 'ACTIVA'` (PostgreSQL) | Cuentas inactivas, bloqueadas o canceladas |
| `uq_usuarios_correo`, `uq_usuarios_cliente` | únicos | Login por correo; un usuario por cliente |
