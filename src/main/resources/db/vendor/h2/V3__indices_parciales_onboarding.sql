-- V3 (solo H2): equivalente de los índices parciales de PostgreSQL. H2 no soporta
-- "CREATE INDEX ... WHERE", así que se crean índices completos sobre las mismas columnas.
CREATE INDEX ix_clientes_activos ON clientes (activo, id);

CREATE INDEX ix_cuentas_estatus ON cuentas (estatus, cliente_id);
