-- Última tasa de cambio consultada de cada moneda, en pesos colombianos por unidad de la moneda.
-- Se usa solo cuando no se puede consultar la TRM de hoy. SQL portable PostgreSQL / Oracle 19c.

CREATE TABLE tasa_de_cambio (
    moneda VARCHAR(30) PRIMARY KEY,
    valor_en_pesos NUMERIC(18,6) NOT NULL,
    fecha DATE NOT NULL
);
