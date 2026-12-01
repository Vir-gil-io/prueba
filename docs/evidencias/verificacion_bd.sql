-- Verificación del esquema en PostgreSQL. Solo lectura, salvo los INSERT de prueba, que se
-- revierten con ROLLBACK. Uso: psql -d onboarding_clientes -f docs/evidencias/verificacion_bd.sql
\pset pager off
\echo '== Migraciones aplicadas'
SELECT version, description, success FROM flyway_schema_history ORDER BY installed_rank;

\echo '== Restricciones por tabla'
SELECT conrelid::regclass AS tabla, conname AS restriccion,
       CASE contype WHEN 'p' THEN 'PRIMARY KEY' WHEN 'f' THEN 'FOREIGN KEY' WHEN 'u' THEN 'UNIQUE' WHEN 'c' THEN 'CHECK' END AS tipo
FROM pg_constraint
WHERE conrelid::regclass::text IN ('clientes', 'domicilios', 'cuentas', 'usuarios')
ORDER BY 1, 3, 2;

\echo '== Índices (incluye los parciales)'
SELECT tablename AS tabla, indexname AS indice, indexdef AS definicion
FROM pg_indexes WHERE tablename IN ('clientes', 'domicilios', 'cuentas', 'usuarios') ORDER BY 1, 2;

\echo '== Llaves foráneas sin índice (debe salir vacío)'
SELECT c.conrelid::regclass AS tabla, a.attname AS columna
FROM pg_constraint c
JOIN pg_attribute a ON a.attrelid = c.conrelid AND a.attnum = ANY (c.conkey)
WHERE c.contype = 'f'
  AND NOT EXISTS (SELECT 1 FROM pg_index i WHERE i.indrelid = c.conrelid AND a.attnum = ANY (i.indkey));

\echo '== Datos tras ejecutar la colección de Postman (baja lógica aplicada al final)'
SELECT c.id, c.nombre, c.apellido_paterno, c.curp, c.activo, c.fecha_baja IS NOT NULL AS tiene_fecha_baja,
       u.activo AS usuario_activo, LEFT(u.password, 7) || '…' AS hash_bcrypt, LENGTH(u.password) AS longitud_hash
FROM clientes c JOIN usuarios u ON u.cliente_id = c.id;
SELECT numero_cuenta, saldo, estatus FROM cuentas ORDER BY id;

\echo '== La base rechaza datos inválidos aunque se salte la API (cada INSERT debe fallar)'
\set ON_ERROR_STOP off
BEGIN;
INSERT INTO cuentas (cliente_id, numero_cuenta, saldo) SELECT id, '9999999999', -1 FROM clientes LIMIT 1;
ROLLBACK;
BEGIN;
INSERT INTO cuentas (cliente_id, numero_cuenta, saldo) SELECT id, '12345', 0 FROM clientes LIMIT 1;
ROLLBACK;
BEGIN;
INSERT INTO clientes (fecha_nacimiento, sexo, ingreso_mensual, nombre, apellido_paterno, apellido_materno, curp, rfc,
                      nacionalidad, estado_civil, correo, telefono_movil, ocupacion, empresa)
VALUES ('1990-01-01', 'H', 1000, 'ANA', 'LOPEZ', 'RUIZ', 'CURP-INVALIDA', 'RFC', 'MEXICANA', 'SOLTERO',
        'ana@correo.com', '123', 'X', 'Y');
ROLLBACK;
BEGIN;
UPDATE clientes SET activo = FALSE, fecha_baja = NULL;
ROLLBACK;
\set ON_ERROR_STOP on

\echo '== Plan de consulta: búsqueda por CURP usa el índice único'
SET enable_seqscan = off;
EXPLAIN (COSTS OFF) SELECT * FROM clientes WHERE curp = 'PELJ900515HDFRPN09';
\echo '== Plan de consulta: cuentas activas de un cliente usa el índice parcial'
EXPLAIN (COSTS OFF) SELECT * FROM cuentas WHERE cliente_id = 1 AND estatus = 'ACTIVA';
\echo '== Plan de consulta: clientes activos usa el índice parcial'
EXPLAIN (COSTS OFF) SELECT id FROM clientes WHERE activo ORDER BY id;
RESET enable_seqscan;
