-- =====================================================================================
-- V6 (solo PostgreSQL): índice parcial para la conciliación de pagos. Solo indexa los pagos
-- sin resultado definitivo (normalmente unos cuantos), así que ocupa muy poca memoria
-- aunque la tabla crezca. Su equivalente para H2 está en db/vendor/h2.
-- =====================================================================================

CREATE INDEX ix_pagos_servicio_por_verificar ON pagos_servicio (fecha_proxima_verificacion)
    WHERE estatus IN ('PENDIENTE', 'EN_VERIFICACION');
