CREATE SEQUENCE organizador_seq START WITH 1 INCREMENT BY 50;
CREATE SEQUENCE evento_seq START WITH 1 INCREMENT BY 50;
CREATE SEQUENCE sequence_participante START WITH 1 INCREMENT BY 1;

CREATE TABLE organizador (
    id BIGINT PRIMARY KEY,
    nombre VARCHAR(255) NOT NULL UNIQUE
);

CREATE TABLE evento (
    id BIGINT PRIMARY KEY,
    nombre VARCHAR(255) NOT NULL UNIQUE,
    descripcion VARCHAR(255) NOT NULL,
    organizador_id BIGINT,
    tipo VARCHAR(255) NOT NULL,
    fecha_inicio TIMESTAMP(6),
    fecha_fin TIMESTAMP(6),
    CONSTRAINT fk_evento_organizador FOREIGN KEY (organizador_id) REFERENCES organizador (id),
    CONSTRAINT ck_evento_tipo CHECK (CASE tipo
        WHEN 'CONGRESO' THEN TRUE
        WHEN 'FERIA_MUESTRAS' THEN TRUE
        WHEN 'EXPOSICION' THEN TRUE
        WHEN 'SEMINARIO' THEN TRUE
        WHEN 'SIMPOSIO' THEN TRUE
        ELSE FALSE
    END)
);

CREATE TABLE participante (
    id BIGINT PRIMARY KEY,
    nombre VARCHAR(255) NOT NULL,
    usuario VARCHAR(255) NOT NULL UNIQUE,
    contrasenia VARCHAR(255) NOT NULL,
    evento_id BIGINT NOT NULL,
    CONSTRAINT fk_participante_evento FOREIGN KEY (evento_id) REFERENCES evento (id)
);

CREATE INDEX idx_evento_organizador ON evento (organizador_id);
CREATE INDEX idx_participante_evento ON participante (evento_id);
