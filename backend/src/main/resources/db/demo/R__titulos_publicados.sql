UPDATE interaccion
SET nombre = SUBSTR(nombre, 8)
WHERE UPPER(nombre) LIKE '[DEMO] %';

UPDATE reporte_publicado
SET titulo = SUBSTR(titulo, 8)
WHERE UPPER(titulo) LIKE '[DEMO] %';
