-- Aporte no monetario del aliado y de la entidad: un texto libre por interacción.
-- Se escribe sin la palabra COLUMN, que Oracle 19c no admite (PostgreSQL sí la acepta, pero es opcional).
-- Las interacciones que ya existen quedan con los dos campos vacíos.

ALTER TABLE interaccion ADD aporte_no_monetario_aliado VARCHAR(4000);
ALTER TABLE interaccion ADD aporte_no_monetario_entidad VARCHAR(4000);
