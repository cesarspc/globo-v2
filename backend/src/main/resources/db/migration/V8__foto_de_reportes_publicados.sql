-- Las cifras de cada reporte publicado el día en que se publicó (#14), para compararlas con las de hoy (#14b).
-- Una fila por celda de la tabla, con su posición, para rearmarla igual. SQL portable a Oracle 19c (ver CLAUDE.md).

CREATE TABLE reporte_publicado_cifra (
    reporte_publicado_id INTEGER NOT NULL REFERENCES reporte_publicado (id),
    posicion_fila INTEGER NOT NULL,
    posicion_columna INTEGER NOT NULL,
    grupo VARCHAR(250) NOT NULL,
    columna VARCHAR(250) NOT NULL,
    valor NUMERIC(18,2) NOT NULL,
    PRIMARY KEY (reporte_publicado_id, posicion_fila, posicion_columna)
);
