-- =====================================================================================
-- V7: rol de los usuarios de acceso (CLIENTE o EJECUTIVO). SQL portable entre PostgreSQL 15+ y H2.
--
-- Un CLIENTE siempre está ligado a un cliente; un EJECUTIVO (personal de la institución) no lo está.
-- Por eso cliente_id deja de ser obligatorio y una restricción CHECK mantiene la regla. La llave
-- única uq_usuarios_cliente sigue garantizando un solo usuario por cliente (los NULL no chocan).
-- Los usuarios existentes son clientes: toman el valor por omisión.
-- =====================================================================================

ALTER TABLE usuarios ADD COLUMN rol VARCHAR(10) DEFAULT 'CLIENTE' NOT NULL;

ALTER TABLE usuarios ALTER COLUMN cliente_id DROP NOT NULL;

ALTER TABLE usuarios ADD CONSTRAINT ck_usuarios_rol CHECK (rol IN ('CLIENTE', 'EJECUTIVO'));

ALTER TABLE usuarios ADD CONSTRAINT ck_usuarios_rol_cliente CHECK (
    (rol = 'CLIENTE' AND cliente_id IS NOT NULL) OR (rol = 'EJECUTIVO' AND cliente_id IS NULL));

COMMENT ON COLUMN usuarios.rol IS 'CLIENTE: solo sus propios datos y pagos; EJECUTIVO: administra a todos los clientes';
