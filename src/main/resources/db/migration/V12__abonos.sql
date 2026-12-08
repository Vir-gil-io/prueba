-- =====================================================================================
-- V12: Abonos del ejecutivo en movimientos_cuenta.
--
-- Un abono suma saldo a una cuenta sin pago de servicio: lo registra un EJECUTIVO con un concepto y
-- una clave de idempotencia, para que un reintento de la misma petición no abone dos veces.
--
--   * ck_movimientos_cuenta_origen: un ABONO no tiene pago y siempre tiene ejecutivo, concepto y
--     clave; un CARGO o REINTEGRO siempre tiene pago y nunca ejecutivo.
--   * uq_movimientos_cuenta_idempotencia: una clave por cuenta (varios NULL permitidos en PostgreSQL
--     y H2, que son los cargos y reintegros).
-- =====================================================================================

ALTER TABLE movimientos_cuenta ALTER COLUMN pago_id DROP NOT NULL;
ALTER TABLE movimientos_cuenta DROP CONSTRAINT ck_movimientos_cuenta_tipo;
ALTER TABLE movimientos_cuenta ADD COLUMN ejecutivo_id INTEGER;
ALTER TABLE movimientos_cuenta ADD COLUMN concepto VARCHAR(120);
ALTER TABLE movimientos_cuenta ADD COLUMN clave_idempotencia VARCHAR(64);
ALTER TABLE movimientos_cuenta ADD CONSTRAINT ck_movimientos_cuenta_tipo CHECK (tipo IN ('CARGO', 'REINTEGRO', 'ABONO'));
ALTER TABLE movimientos_cuenta ADD CONSTRAINT ck_movimientos_cuenta_origen CHECK (
    (tipo = 'ABONO' AND pago_id IS NULL AND ejecutivo_id IS NOT NULL AND concepto IS NOT NULL AND clave_idempotencia IS NOT NULL)
    OR (tipo IN ('CARGO', 'REINTEGRO') AND pago_id IS NOT NULL AND ejecutivo_id IS NULL));
ALTER TABLE movimientos_cuenta ADD CONSTRAINT fk_movimientos_cuenta_ejecutivo FOREIGN KEY (ejecutivo_id) REFERENCES usuarios (id) ON DELETE RESTRICT;
ALTER TABLE movimientos_cuenta ADD CONSTRAINT uq_movimientos_cuenta_idempotencia UNIQUE (cuenta_id, clave_idempotencia);
CREATE INDEX ix_movimientos_cuenta_tipo_fecha ON movimientos_cuenta (tipo, fecha);
