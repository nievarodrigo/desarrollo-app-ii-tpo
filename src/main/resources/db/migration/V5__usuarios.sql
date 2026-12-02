-- Cuentas en la base (antes vivían en memoria y se perdían al reiniciar: DEF-15).
-- La clave sólo existe como hash PBKDF2 con sal; el rol nunca lo elige el cliente.
CREATE TABLE usuario (
    email      VARCHAR(120) PRIMARY KEY,
    nombre     VARCHAR(80)  NOT NULL,
    rol        VARCHAR(20)  NOT NULL,
    clave_hash VARCHAR(200) NOT NULL,
    creado_en  TIMESTAMP    NOT NULL
);
