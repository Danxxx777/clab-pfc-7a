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
CREATE TABLE IF NOT EXISTS clab_renovacion (
    hash VARCHAR(64) PRIMARY KEY,
    sesion_id VARCHAR(36) NOT NULL REFERENCES clab_sesion(id),
    expira BIGINT NOT NULL,
    consumido BOOLEAN NOT NULL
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
CREATE TABLE IF NOT EXISTS clab_periodo (
    id BIGINT PRIMARY KEY, inicio BIGINT NOT NULL, fin BIGINT NOT NULL, activo BOOLEAN NOT NULL,
    CHECK (fin > inicio)
);
CREATE TABLE IF NOT EXISTS clab_asignatura (
    id BIGINT PRIMARY KEY, nombre VARCHAR(250) NOT NULL, activo BOOLEAN NOT NULL
);
CREATE TABLE IF NOT EXISTS clab_docencia (
    usuario VARCHAR(100) NOT NULL REFERENCES clab_usuario(usuario),
    periodo_id BIGINT NOT NULL REFERENCES clab_periodo(id),
    asignatura_id BIGINT NOT NULL REFERENCES clab_asignatura(id),
    PRIMARY KEY (usuario, periodo_id, asignatura_id)
);
CREATE TABLE IF NOT EXISTS clab_migracion_permiso (
    version INTEGER PRIMARY KEY
);
