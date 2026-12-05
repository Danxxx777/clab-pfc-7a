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
CREATE TABLE IF NOT EXISTS clab_rol (
    nombre VARCHAR(40) PRIMARY KEY
);
CREATE TABLE IF NOT EXISTS clab_rol_permiso (
    rol VARCHAR(40) NOT NULL REFERENCES clab_rol(nombre),
    permiso VARCHAR(100) NOT NULL,
    PRIMARY KEY (rol, permiso)
);
CREATE TABLE IF NOT EXISTS clab_usuario_rol (
    usuario VARCHAR(100) NOT NULL REFERENCES clab_usuario(usuario),
    rol VARCHAR(40) NOT NULL REFERENCES clab_rol(nombre),
    PRIMARY KEY (usuario, rol)
);
