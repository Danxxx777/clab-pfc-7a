CREATE TABLE IF NOT EXISTS clab_usuario (
    usuario VARCHAR(100) PRIMARY KEY,
    password_hash VARCHAR(100) NOT NULL,
    activo BOOLEAN NOT NULL
);
CREATE TABLE IF NOT EXISTS clab_sesion (
    id VARCHAR(36) PRIMARY KEY,
    usuario VARCHAR(100) NOT NULL REFERENCES clab_usuario(usuario),
    expira BIGINT NOT NULL,
    revocada BOOLEAN NOT NULL
);
