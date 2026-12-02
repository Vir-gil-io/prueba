-- V6 (solo H2): equivalente del índice parcial de PostgreSQL para la conciliación de pagos.
-- H2 no soporta "CREATE INDEX ... WHERE": se indexan estatus y fecha completos.
CREATE INDEX ix_pagos_servicio_por_verificar ON pagos_servicio (estatus, fecha_proxima_verificacion);
