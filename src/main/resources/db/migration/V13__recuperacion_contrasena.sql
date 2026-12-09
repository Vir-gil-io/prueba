-- =====================================================================================
-- V13: Restablecer la contraseña olvidada con un código enviado al correo.
--
--   * recuperaciones_contrasena: un renglón por código enviado con éxito. Solo se guarda el HMAC del
--     código (nunca el código) ligado al id del renglón. Sirve solo el último código del usuario,
--     mientras no venza (10 minutos), no se haya usado y le queden intentos. Los renglones también
--     limitan los envíos por usuario (espera entre envíos y máximo por hora).
-- =====================================================================================

CREATE TABLE recuperaciones_contrasena (
    id          VARCHAR(36)              NOT NULL,
    usuario_id  INTEGER                  NOT NULL,
    codigo_hmac VARCHAR(44)              NOT NULL,
    fecha_envio TIMESTAMP WITH TIME ZONE NOT NULL,
    expira      TIMESTAMP WITH TIME ZONE NOT NULL,
    intentos    SMALLINT                 NOT NULL,
    fecha_uso   TIMESTAMP WITH TIME ZONE,
    CONSTRAINT pk_recuperaciones_contrasena PRIMARY KEY (id),
    CONSTRAINT fk_recuperaciones_usuario FOREIGN KEY (usuario_id) REFERENCES usuarios (id) ON DELETE CASCADE,
    CONSTRAINT ck_recuperaciones_intentos CHECK (intentos >= 0)
);

CREATE INDEX ix_recuperaciones_usuario_fecha ON recuperaciones_contrasena (usuario_id, fecha_envio);
