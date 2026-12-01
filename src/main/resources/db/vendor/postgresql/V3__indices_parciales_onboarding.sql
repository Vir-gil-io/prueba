-- =====================================================================================
-- V3 (solo PostgreSQL): índices parciales para las consultas de registros activos.
-- Solo indexan las filas que cumplen la condición, así que ocupan menos memoria que un
-- índice completo y PostgreSQL los usa en "clientes activos" y "cuentas activas".
-- H2 no soporta índices parciales; su equivalente está en db/vendor/h2.
-- =====================================================================================

CREATE INDEX ix_clientes_activos ON clientes (id) WHERE activo;

CREATE INDEX ix_cuentas_activas ON cuentas (cliente_id) WHERE estatus = 'ACTIVA';

-- Búsqueda por estatus distinto de ACTIVA (INACTIVA, BLOQUEADA, CANCELADA): pocas filas.
CREATE INDEX ix_cuentas_estatus_no_activas ON cuentas (estatus) WHERE estatus <> 'ACTIVA';
